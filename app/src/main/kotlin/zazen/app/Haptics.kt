package zazen.app

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** What each touch effect means here. All of them exist on every Android version supported. */
object Haptics {
    val PickUp = HapticFeedbackType.ContextClick
    val Place = HapticFeedbackType.VirtualKey
    val Win = HapticFeedbackType.LongPress
}

/** Stands in for the real thing when haptics are switched off. */
object NoHaptics : HapticFeedback {
    override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) = Unit
}
