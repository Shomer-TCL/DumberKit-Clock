package org.fossify.clock.activities

internal enum class WidgetConfigurationLaunch {
    INVALID,
    COLORS,
    WIDGET;

    fun shouldApplyDigitalDefaults(alreadySetUp: Boolean, isSimplePhone: Boolean): Boolean =
        this == WIDGET && !alreadySetUp && isSimplePhone

    companion object {
        fun from(widgetId: Int, customizingColors: Boolean): WidgetConfigurationLaunch = when {
            customizingColors -> COLORS
            widgetId > 0 -> WIDGET
            else -> INVALID
        }
    }
}
