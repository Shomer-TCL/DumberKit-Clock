package org.fossify.clock.dialogs

import org.fossify.clock.helpers.DATA_EXPORT_EXTENSION
import org.junit.Assert.assertEquals
import org.junit.Test

class ExportPickerNameTest {
    @Test fun validNameHandsOnlyBasenameAndExtensionToThePicker() {
        val names = mutableListOf<String>()
        val published = exportPickerName("alarms_local") { checked -> names += checked; true }
        assertEquals(listOf("alarms_local"), names)
        assertEquals(ExportPickerName.Suggested("alarms_local" + DATA_EXPORT_EXTENSION), published)
    }

    @Test fun emptyAndInvalidInputDoNotProduceAPickerName() {
        assertEquals(ExportPickerName.Empty, exportPickerName("") { error("empty name was validated") })
        assertEquals(ExportPickerName.Invalid, exportPickerName("invalid") { false })
    }
}
