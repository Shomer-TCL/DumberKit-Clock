package org.fossify.clock.dialogs

import org.fossify.clock.helpers.DATA_EXPORT_EXTENSION

internal sealed interface ExportPickerName {
    data object Empty : ExportPickerName
    data object Invalid : ExportPickerName
    data class Suggested(val value: String) : ExportPickerName
}

/** Android's document picker chooses the actual destination and resolves any name conflicts. */
internal fun exportPickerName(value: String, validFilename: (String) -> Boolean): ExportPickerName =
    when {
        value.isEmpty() -> ExportPickerName.Empty
        !validFilename(value) -> ExportPickerName.Invalid
        else -> ExportPickerName.Suggested(value + DATA_EXPORT_EXTENSION)
    }
