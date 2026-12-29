'use strict';

const express = require('express');
const { Firestore, FieldValue } = require('@google-cloud/firestore');

const PORT = Number(process.env.PORT) || 8080;
const DATABASE_ID = process.env.FIRESTORE_DATABASE_ID || 'pilsa-debug-db';
const PROJECT_ID = process.env.GCP_PROJECT_ID || undefined;
const COLLECTION = 'debug_attempts';

const MAX_ATTEMPTS_PER_BATCH = 30;
const MAX_POLYLINES_JSON_LEN = 65536;
const RATE_WINDOW_MS = 60_000;
const RATE_MAX_REQUESTS = 120;

const firestore = new Firestore({
  projectId: PROJECT_ID,
  databaseId: DATABASE_ID,
});

const app = express();
app.disable('x-powered-by');
app.set('trust proxy', true);
app.use(express.json({ limit: '512kb' }));

// Simple in-memory IP rate limiter (single Starter Tier instance)
const ipBuckets = new Map();
function rateLimit(req, res, next) {
  const now = Date.now();
  const ip = req.ip || req.socket.remoteAddress || 'unknown';
  let bucket = ipBuckets.get(ip);
  if (!bucket || now - bucket.windowStart >= RATE_WINDOW_MS) {
    bucket = { windowStart: now, count: 0 };
    ipBuckets.set(ip, bucket);
  }
  bucket.count += 1;

  if (ipBuckets.size > 1000) {
    for (const [k, v] of ipBuckets.entries()) {
      if (now - v.windowStart >= RATE_WINDOW_MS) ipBuckets.delete(k);
    }
  }

  if (bucket.count > RATE_MAX_REQUESTS) {
    return res.status(429).json({ ok: false, error: 'rate_limit_exceeded' });
  }
  return next();
}

function asBoundedString(value, maxLen, fieldName, { allowEmpty = false } = {}) {
  if (typeof value !== 'string') {
    throw new Error(`${fieldName} must be a string`);
  }
  const trimmed = value.trim();
  if (!allowEmpty && trimmed.length === 0) {
    throw new Error(`${fieldName} must not be empty`);
  }
  if (trimmed.length > maxLen) {
    throw new Error(`${fieldName} exceeds max length ${maxLen}`);
  }
  return trimmed;
}

function asOptionalBoundedString(value, maxLen, fieldName) {
  if (value === null || value === undefined) return null;
  if (typeof value !== 'string') {
    throw new Error(`${fieldName} must be a string or null`);
  }
  const trimmed = value.trim();
  if (trimmed.length > maxLen) {
    throw new Error(`${fieldName} exceeds max length ${maxLen}`);
  }
  return trimmed.length === 0 ? null : trimmed;
}

function asFiniteNumber(value, fieldName, { min = -Infinity, max = Infinity } = {}) {
  if (typeof value !== 'number' || !Number.isFinite(value)) {
    throw new Error(`${fieldName} must be a finite number`);
  }
  if (value < min || value > max) {
    throw new Error(`${fieldName} out of range [${min}, ${max}]`);
  }
  return value;
}

function asInt(value, fieldName, { min = -1_000_000, max = 1_000_000 } = {}) {
  const num = asFiniteNumber(value, fieldName, { min, max });
  if (!Number.isInteger(num)) {
    throw new Error(`${fieldName} must be an integer`);
  }
  return num;
}

function asBoolean(value, fieldName, defaultValue = undefined) {
  if (value === undefined && defaultValue !== undefined) return defaultValue;
  if (typeof value !== 'boolean') {
    throw new Error(`${fieldName} must be a boolean`);
  }
  return value;
}

function normalizePolylinesJson(attempt, idx) {
  // Firestore forbids nested arrays directly, so always persist as compact JSON string.
  if (typeof attempt.polylinesJson === 'string') {
    if (attempt.polylinesJson.length > MAX_POLYLINES_JSON_LEN) {
      throw new Error(`attempts[${idx}].polylinesJson exceeds max length ${MAX_POLYLINES_JSON_LEN}`);
    }
    let parsed;
    try {
      parsed = JSON.parse(attempt.polylinesJson);
    } catch {
      throw new Error(`attempts[${idx}].polylinesJson must be valid JSON`);
    }
    if (!Array.isArray(parsed) || parsed.length > 24) {
      throw new Error(`attempts[${idx}].polylinesJson must encode up to 24 strokes`);
    }
    return attempt.polylinesJson;
  }

  if (attempt.polylines === undefined || attempt.polylines === null) {
    return '[]';
  }

  if (!Array.isArray(attempt.polylines) || attempt.polylines.length > 24) {
    throw new Error(`attempts[${idx}].polylines must be an array with at most 24 strokes`);
  }
  const sanitized = attempt.polylines.map((stroke, sIdx) => {
    if (!Array.isArray(stroke) || stroke.length > 120) {
      throw new Error(`attempts[${idx}].polylines[${sIdx}] must have at most 120 points`);
    }
    return stroke.map((pt, pIdx) => {
      if (!Array.isArray(pt) || pt.length !== 2) {
        throw new Error(`attempts[${idx}].polylines[${sIdx}][${pIdx}] must be [x, y]`);
      }
      const x = asFiniteNumber(pt[0], `polylines[${sIdx}][${pIdx}][0]`, { min: -2, max: 3 });
      const y = asFiniteNumber(pt[1], `polylines[${sIdx}][${pIdx}][1]`, { min: -2, max: 3 });
      return [Math.round(x * 1000) / 1000, Math.round(y * 1000) / 1000];
    });
  });

  const encoded = JSON.stringify(sanitized);
  if (encoded.length > MAX_POLYLINES_JSON_LEN) {
    throw new Error(`attempts[${idx}].polylines exceeds encoded size limit`);
  }
  return encoded;
}

function validateBatchPayload(body) {
  if (!body || typeof body !== 'object' || Array.isArray(body)) {
    throw new Error('Request body must be a JSON object');
  }

  const appVersion = asBoundedString(body.appVersion, 64, 'appVersion');
  const versionCode = asInt(body.versionCode, 'versionCode', { min: 0, max: 100_000_000 });
  const deviceModel = asBoundedString(body.deviceModel, 128, 'deviceModel');
  const androidSdk = asInt(body.androidSdk, 'androidSdk', { min: 1, max: 100 });
  const clientSentAt =
    body.clientSentAt === undefined || body.clientSentAt === null
      ? null
      : asFiniteNumber(body.clientSentAt, 'clientSentAt', { min: 0, max: 9_999_999_999_999 });
  const smokeTest = asBoolean(body.smokeTest, 'smokeTest', false);

  if (!Array.isArray(body.attempts) || body.attempts.length < 1 || body.attempts.length > MAX_ATTEMPTS_PER_BATCH) {
    throw new Error(`attempts must be an array with 1..${MAX_ATTEMPTS_PER_BATCH} items`);
  }

  const attempts = body.attempts.map((a, idx) => {
    if (!a || typeof a !== 'object' || Array.isArray(a)) {
      throw new Error(`attempts[${idx}] must be an object`);
    }
    return {
      sessionId: asFiniteNumber(a.sessionId, `attempts[${idx}].sessionId`, { min: -1, max: 9_999_999_999_999 }),
      sessionType: asBoundedString(a.sessionType, 32, `attempts[${idx}].sessionType`),
      fontId: asBoundedString(a.fontId, 64, `attempts[${idx}].fontId`),
      cardIndex: asInt(a.cardIndex, `attempts[${idx}].cardIndex`, { min: 0, max: 10_000 }),
      slotIndex: asInt(a.slotIndex, `attempts[${idx}].slotIndex`, { min: 0, max: 10_000 }),
      targetChar: asBoundedString(a.targetChar, 4, `attempts[${idx}].targetChar`),
      structureType: asBoundedString(a.structureType, 32, `attempts[${idx}].structureType`),
      choIndex: asInt(a.choIndex, `attempts[${idx}].choIndex`, { min: -1, max: 100 }),
      jungIndex: asInt(a.jungIndex, `attempts[${idx}].jungIndex`, { min: -1, max: 100 }),
      jongIndex: asInt(a.jongIndex, `attempts[${idx}].jongIndex`, { min: 0, max: 100 }),
      cellStage: asBoundedString(a.cellStage, 32, `attempts[${idx}].cellStage`),
      brushSizeRatio: asFiniteNumber(a.brushSizeRatio, `attempts[${idx}].brushSizeRatio`, { min: 0, max: 2 }),
      inkLengthRatio: asFiniteNumber(a.inkLengthRatio, `attempts[${idx}].inkLengthRatio`, { min: 0, max: 100 }),
      invalidFlag: asBoundedString(a.invalidFlag, 32, `attempts[${idx}].invalidFlag`),
      scoreTotal: asFiniteNumber(a.scoreTotal, `attempts[${idx}].scoreTotal`, { min: 0, max: 100 }),
      scoreAlignment: asFiniteNumber(a.scoreAlignment, `attempts[${idx}].scoreAlignment`, { min: 0, max: 100 }),
      scoreSize: asFiniteNumber(a.scoreSize, `attempts[${idx}].scoreSize`, { min: 0, max: 100 }),
      scoreSimilarity: asFiniteNumber(a.scoreSimilarity, `attempts[${idx}].scoreSimilarity`, { min: 0, max: 100 }),
      scoreZoneBalance: asFiniteNumber(a.scoreZoneBalance, `attempts[${idx}].scoreZoneBalance`, { min: 0, max: 100 }),
      scoreTilt: asFiniteNumber(a.scoreTilt, `attempts[${idx}].scoreTilt`, { min: 0, max: 100 }),
      weakMetric: asOptionalBoundedString(a.weakMetric, 32, `attempts[${idx}].weakMetric`),
      tipCode: asBoundedString(a.tipCode, 64, `attempts[${idx}].tipCode`),
      shouldSuggestRetry: asBoolean(a.shouldSuggestRetry, `attempts[${idx}].shouldSuggestRetry`),
      polylinesJson: normalizePolylinesJson(a, idx),
    };
  });

  return {
    meta: { appVersion, versionCode, deviceModel, androidSdk, clientSentAt, smokeTest },
    attempts,
  };
}

app.get('/healthz', (_req, res) => {
  res.status(200).json({ ok: true, databaseId: DATABASE_ID });
});

app.post('/api/v1/attempts', rateLimit, async (req, res) => {
  let validated;
  try {
    validated = validateBatchPayload(req.body);
  } catch (err) {
    return res.status(400).json({ ok: false, error: err.message });
  }

  try {
    const receivedAtMs = Date.now();
    const batch = firestore.batch();
    const writtenIds = [];

    for (const attempt of validated.attempts) {
      const ref = firestore.collection(COLLECTION).doc();
      writtenIds.push(ref.id);
      batch.set(ref, {
        ...attempt,
        ...validated.meta,
        receivedAt: FieldValue.serverTimestamp(),
        receivedAtMs,
      });
    }

    await batch.commit();
    return res.status(201).json({ ok: true, count: writtenIds.length, ids: writtenIds });
  } catch (err) {
    console.error('Failed to write telemetry batch:', err.code || err.name, err.message);
    return res.status(500).json({ ok: false, error: 'firestore_write_failed' });
  }
});

app.use((err, _req, res, _next) => {
  if (err && err.type === 'entity.too.large') {
    return res.status(413).json({ ok: false, error: 'payload_too_large' });
  }
  if (err && err.type === 'entity.parse.failed') {
    return res.status(400).json({ ok: false, error: 'invalid_json' });
  }
  console.error('Unhandled error:', err && err.message);
  return res.status(500).json({ ok: false, error: 'internal_error' });
});

app.listen(PORT, '0.0.0.0', () => {
  console.log(`pilsa-debug-telemetry listening on port ${PORT} (db=${DATABASE_ID})`);
});
