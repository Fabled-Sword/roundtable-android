package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A `@role` has to survive the flatten.
 *
 * A person's mention arrives as an `<a>`, which the platform parser turns into a
 * link span. A role's is a `<span>` carrying a CSS custom property, and the
 * parser drops both — so without this step `@Moderators` reads as ordinary text
 * that somebody could equally have typed by hand. Everything here is about the
 * step that runs BEFORE the flatten, because afterwards the information is gone.
 */
class RoleMentionTest {
    private fun chip(label: String = "Moderators", color: String? = "#B4443C") =
        buildString {
            append("""<span class="mention mention--role" data-role-id="r1"""")
            if (color != null) append(""" style="--role-color:$color"""")
            append(">@$label</span>")
        }

    @Test
    fun `a role chip becomes coloured bold text`() {
        val styled = styleRoleMentions("<p>ping ${chip()}</p>")

        assertEquals("""<p>ping <font color="#B4443C"><b>@Moderators</b></font></p>""", styled)
    }

    @Test
    fun `a chip with no colour is still bold`() {
        // The part that matters is that a role mention doesn't look like prose.
        val styled = styleRoleMentions(chip(color = null))

        assertEquals("<b>@Moderators</b>", styled)
    }

    @Test
    fun `several chips in one message are all styled`() {
        val styled = styleRoleMentions(chip("Moderators") + " and " + chip("Admins"))

        assertTrue(styled.contains("<b>@Moderators</b>"))
        assertTrue(styled.contains("<b>@Admins</b>"))
        assertFalse(styled.contains("<span"))
    }

    @Test
    fun `a person's mention is left alone`() {
        // It arrives as an anchor and already survives the flatten as a link.
        val html = """<a class="mention" href="/u/ana" data-user-id="u1">@Ana</a>"""

        assertEquals(html, styleRoleMentions(html))
    }

    @Test
    fun `an ordinary span is left alone`() {
        val html = """<span class="spoiler">hidden</span>"""

        assertEquals(html, styleRoleMentions(html))
    }

    @Test
    fun `a body with no role mention is untouched`() {
        val html = "<p>just talking</p>"

        assertEquals(html, styleRoleMentions(html))
    }

    @Test
    fun `the label survives even when it carries an escaped character`() {
        val styled = styleRoleMentions(chip("Q&amp;A"))

        assertTrue(styled.contains("@Q&amp;A"))
    }
}
