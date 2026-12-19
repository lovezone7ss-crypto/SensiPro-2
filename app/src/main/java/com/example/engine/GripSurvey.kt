package com.example.engine

enum class FingerSize(val label: String, val offsetPoints: Int) {
    SMALL("Small fingers", +4),
    MEDIUM("Medium fingers", 0),
    LARGE("Large fingers / thumbs", -5)
}

enum class GripStyle(val label: String, val offsetPoints: Int) {
    TWO_FINGER("2-finger claw", +6),
    FOUR_FINGER("4-finger claw", 0),
    THUMB_ONLY("Thumb only", -6),
    MIXED("Mixed / custom layout", 0)
}

enum class DeviceHold(val label: String) {
    BOTH_HANDS("Both hands"),
    ONE_HAND("One hand"),
    TABLET_GRIP("Tablet-style grip")
}

data class GripSurveyAnswers(
    val finger: FingerSize = FingerSize.MEDIUM,
    val grip: GripStyle = GripStyle.FOUR_FINGER,
    val hold: DeviceHold = DeviceHold.BOTH_HANDS,
    val completed: Boolean = false
) {
    fun encode(): String = "$finger|$grip|$hold|${if (completed) 1 else 0}"

    companion object {
        fun decode(s: String?): GripSurveyAnswers? {
            val p = s?.split('|') ?: return null
            if (p.size != 4) return null
            return try {
                GripSurveyAnswers(
                    finger = FingerSize.valueOf(p[0]),
                    grip = GripStyle.valueOf(p[1]),
                    hold = DeviceHold.valueOf(p[2]),
                    completed = p[3] == "1"
                )
            } catch (_: Exception) {
                null
            }
        }
    }
}

object GripBias {
    fun totalOffsetPoints(a: GripSurveyAnswers): Int =
        if (!a.completed) 0 else a.finger.offsetPoints + a.grip.offsetPoints
}
