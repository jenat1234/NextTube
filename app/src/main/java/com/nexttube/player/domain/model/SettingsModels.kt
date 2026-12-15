package com.nexttube.player.domain.model

enum class ThemeMode(val label: String) {
    SYSTEM("System Default"),
    DARK("Dark Mode"),
    LIGHT("Light Mode")
}

enum class AccentColorOption(val label: String, val hex: Long) {
    CRIMSON("Crimson", 0xFFFF2D55),
    ELECTRIC_BLUE("Electric Blue", 0xFF2979FF),
    EMERALD("Emerald", 0xFF00C853),
    AMBER("Amber", 0xFFFFAB00),
    VIOLET("Violet", 0xFFAA00FF),
    TEAL("Teal", 0xFF00BFA5)
}

enum class OrientationPreference(val label: String) {
    AUTO("Auto (Sensor)"),
    LANDSCAPE("Landscape"),
    PORTRAIT("Portrait")
}

enum class SubtitleColorOption(val label: String, val argb: Int) {
    WHITE("White", 0xFFFFFFFF.toInt()),
    YELLOW("Yellow", 0xFFFFEB3B.toInt()),
    CYAN("Cyan", 0xFF00E5FF.toInt()),
    GREEN("Green", 0xFF69F0AE.toInt())
}

enum class SubtitlePositionOption(val label: String, val bottomFraction: Float) {
    BOTTOM("Bottom", 0.08f),
    LOWER_MID("Raised", 0.16f),
    TOP("Top", 0.85f)
}

data class PlaybackSettings(
    val defaultSpeed: Float = 1.0f,
    val rememberSpeed: Boolean = true,
    val resetSpeedForNewVideo: Boolean = false,
    val orientationPreference: OrientationPreference = OrientationPreference.AUTO,
    val autoRotate: Boolean = true,
    val autoPlayNext: Boolean = true,
    val resumePlayback: Boolean = true,
    val defaultSkipSeconds: Int = 10,
    val preferredQualityHeight: Int = 0 // 0 = Auto (Highest)
)

data class GestureSettings(
    val doubleTapEnabled: Boolean = true,
    val doubleTapIntervalSeconds: Int = 10,
    val brightnessGestureEnabled: Boolean = true,
    val volumeGestureEnabled: Boolean = true,
    val holdTo2xEnabled: Boolean = true,
    val horizontalSeekEnabled: Boolean = true,
    val pinchToZoomEnabled: Boolean = true
)

data class SubtitleSettings(
    val textSizeSp: Float = 18f,
    val color: SubtitleColorOption = SubtitleColorOption.WHITE,
    val backgroundOpacity: Float = 0.55f,
    val position: SubtitlePositionOption = SubtitlePositionOption.BOTTOM,
    val defaultLanguage: String = "en"
)

data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val accentColor: AccentColorOption = AccentColorOption.CRIMSON,
    val compactControls: Boolean = false
)

data class BackgroundSettings(
    val backgroundPlaybackEnabled: Boolean = true,
    val pipEnabled: Boolean = true,
    val audioOnlyByDefault: Boolean = false
)

data class AppSettings(
    val playback: PlaybackSettings = PlaybackSettings(),
    val gestures: GestureSettings = GestureSettings(),
    val subtitles: SubtitleSettings = SubtitleSettings(),
    val appearance: AppearanceSettings = AppearanceSettings(),
    val background: BackgroundSettings = BackgroundSettings()
)
