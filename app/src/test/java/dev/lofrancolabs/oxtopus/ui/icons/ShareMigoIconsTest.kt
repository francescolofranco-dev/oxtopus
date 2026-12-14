package dev.lofrancolabs.oxtopus.ui.icons

import androidx.compose.ui.graphics.vector.VectorGroup
import dev.lofrancolabs.oxtopus.model.IconKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShareMigoIconsTest {

    @Test
    fun allIconKeysAndStandaloneVectors_buildWithNonEmptyPaths() {
        val allVectors = IconKey.entries.map { ShareMigoIcons.forKey(it) } + listOf(
            ShareMigoIcons.Octopus,
            ShareMigoIcons.RotateLeft,
            ShareMigoIcons.RotateRight,
            ShareMigoIcons.Eye,
            ShareMigoIcons.Calendar,
            ShareMigoIcons.Link,
            ShareMigoIcons.Share,
            ShareMigoIcons.Trash,
            ShareMigoIcons.Edit,
            ShareMigoIcons.ArrowLeft,
            ShareMigoIcons.ArrowRight,
            ShareMigoIcons.BookOpen,
            ShareMigoIcons.ChevronDown,
            ShareMigoIcons.ChevronUp,
            ShareMigoIcons.Search,
            ShareMigoIcons.UserPlus,
            ShareMigoIcons.SimplifyDebts,
            ShareMigoIcons.LogOut,
            ShareMigoIcons.Equals,
            ShareMigoIcons.Close,
            ShareMigoIcons.Appearance,
            ShareMigoIcons.PieChart,
            ShareMigoIcons.Bell,
            ShareMigoIcons.Mail,
            ShareMigoIcons.Sliders,
            ShareMigoIcons.Star,
            ShareMigoIcons.Shield
        )

        allVectors.forEach { vector ->
            assertTrue(
                "Expected non-empty vector children for ${vector.name}",
                hasNodes(vector.root)
            )
        }
        assertEquals(5, ShareMigoIcons.Share.root.size)
    }

    private fun hasNodes(group: VectorGroup): Boolean {
        return group.size > 0
    }
}
