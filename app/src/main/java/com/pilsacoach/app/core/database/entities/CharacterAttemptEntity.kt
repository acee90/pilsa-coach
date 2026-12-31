package com.pilsacoach.app.core.database.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "character_attempts",
    indices = [
        Index(value = ["session_id"]),
        Index(value = ["target_char", "is_baseline"]),
        Index(value = ["structure_type"]),
        Index(value = ["created_at"]),
        Index(value = ["source_attempt_id"]),
    ],
)
data class CharacterAttemptEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "session_id")
    val sessionId: Long,
    @ColumnInfo(name = "card_index")
    val cardIndex: Int,
    @ColumnInfo(name = "slot_index")
    val slotIndex: Int,
    @ColumnInfo(name = "target_char")
    val targetChar: String,
    @ColumnInfo(name = "cell_stage")
    val cellStage: String, // GUIDE, FADE, BLANK, WORD_CELL, SENTENCE_CELL, DIAGNOSTIC
    @ColumnInfo(name = "is_baseline")
    val isBaseline: Boolean,
    @ColumnInfo(name = "cho_index")
    val choIndex: Int,
    @ColumnInfo(name = "jung_index")
    val jungIndex: Int,
    @ColumnInfo(name = "jong_index")
    val jongIndex: Int,
    @ColumnInfo(name = "structure_type")
    val structureType: String,
    @ColumnInfo(name = "strokes_blob", typeAffinity = ColumnInfo.BLOB)
    val strokesBlob: ByteArray,
    @ColumnInfo(name = "brush_size_ratio")
    val brushSizeRatio: Float,
    @ColumnInfo(name = "score_total")
    val scoreTotal: Float,
    @ColumnInfo(name = "score_alignment")
    val scoreAlignment: Float,
    @ColumnInfo(name = "score_size")
    val scoreSize: Float,
    @ColumnInfo(name = "score_similarity")
    val scoreSimilarity: Float,
    @ColumnInfo(name = "score_zone_balance")
    val scoreZoneBalance: Float,
    @ColumnInfo(name = "score_tilt")
    val scoreTilt: Float,
    @ColumnInfo(name = "ink_length_ratio")
    val inkLengthRatio: Float,
    @ColumnInfo(name = "weak_metric")
    val weakMetric: String? = null,
    @ColumnInfo(name = "tip_code")
    val tipCode: String? = null,
    @ColumnInfo(name = "created_at")
    val createdAt: Long,
    @ColumnInfo(name = "source_attempt_id")
    val sourceAttemptId: Long? = null,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is CharacterAttemptEntity) return false
        return id == other.id &&
            sessionId == other.sessionId &&
            cardIndex == other.cardIndex &&
            slotIndex == other.slotIndex &&
            targetChar == other.targetChar &&
            cellStage == other.cellStage &&
            isBaseline == other.isBaseline &&
            choIndex == other.choIndex &&
            jungIndex == other.jungIndex &&
            jongIndex == other.jongIndex &&
            structureType == other.structureType &&
            strokesBlob.contentEquals(other.strokesBlob) &&
            brushSizeRatio == other.brushSizeRatio &&
            scoreTotal == other.scoreTotal &&
            scoreAlignment == other.scoreAlignment &&
            scoreSize == other.scoreSize &&
            scoreSimilarity == other.scoreSimilarity &&
            scoreZoneBalance == other.scoreZoneBalance &&
            scoreTilt == other.scoreTilt &&
            inkLengthRatio == other.inkLengthRatio &&
            weakMetric == other.weakMetric &&
            tipCode == other.tipCode &&
            createdAt == other.createdAt &&
            sourceAttemptId == other.sourceAttemptId
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + sessionId.hashCode()
        result = 31 * result + cardIndex
        result = 31 * result + slotIndex
        result = 31 * result + targetChar.hashCode()
        result = 31 * result + cellStage.hashCode()
        result = 31 * result + isBaseline.hashCode()
        result = 31 * result + choIndex
        result = 31 * result + jungIndex
        result = 31 * result + jongIndex
        result = 31 * result + structureType.hashCode()
        result = 31 * result + strokesBlob.contentHashCode()
        result = 31 * result + brushSizeRatio.hashCode()
        result = 31 * result + scoreTotal.hashCode()
        result = 31 * result + scoreAlignment.hashCode()
        result = 31 * result + scoreSize.hashCode()
        result = 31 * result + scoreSimilarity.hashCode()
        result = 31 * result + scoreZoneBalance.hashCode()
        result = 31 * result + scoreTilt.hashCode()
        result = 31 * result + inkLengthRatio.hashCode()
        result = 31 * result + (weakMetric?.hashCode() ?: 0)
        result = 31 * result + (tipCode?.hashCode() ?: 0)
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + (sourceAttemptId?.hashCode() ?: 0)
        return result
    }
}
