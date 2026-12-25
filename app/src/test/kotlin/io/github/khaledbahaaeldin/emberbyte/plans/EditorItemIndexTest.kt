package io.github.khaledbahaaeldin.emberbyte.plans

import org.junit.Assert.assertEquals
import org.junit.Test

class EditorItemIndexTest {
    @Test fun the_delete_section_follows_the_eight_fixed_cards_plus_whichever_optional_ones_show() {
        assertEquals(8, dangerZoneIndex(hasPreview = false, hasThisCycle = false, hasWhatIf = false))
        assertEquals(9, dangerZoneIndex(hasPreview = true, hasThisCycle = false, hasWhatIf = false))
        assertEquals(11, dangerZoneIndex(hasPreview = true, hasThisCycle = true, hasWhatIf = true))
    }
}
