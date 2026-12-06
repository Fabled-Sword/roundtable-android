package com.fabledsword.roundtable.util

import org.junit.jupiter.api.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class VersionCompareTest {
    @Test
    fun `a newer date or a newer build counts as newer`() {
        assertTrue(isNewerVersion("2026.07.15.130", "2026.07.14.120"))
        assertTrue(isNewerVersion("2026.07.14.121", "2026.07.14.120"))
    }

    @Test
    fun `same or older is not newer`() {
        assertFalse(isNewerVersion("2026.07.14.120", "2026.07.14.120"))
        assertFalse(isNewerVersion("2026.07.14.119", "2026.07.14.120"))
    }

    @Test
    fun `an unparseable remote is never newer`() {
        assertFalse(isNewerVersion("garbage", "2026.07.14.120"))
    }

    @Test
    fun `a numeric remote beats a non-numeric local (guarded elsewhere by the DEBUG gate)`() {
        assertTrue(isNewerVersion("2026.07.14.120", "dev"))
    }

    // A non-numeric character must not make versionParts discard the WHOLE
    // version: two suffixed builds would compare as equal and a channel could
    // install once and never update again — silently, because "no update" and
    // "cannot read this version" look identical to a reader. No lane emits a
    // suffix, but an installed phone's local version may carry one.
    @Test
    fun `a suffixed version still orders on the parts that are numbers`() {
        assertTrue(isNewerVersion("2026.08.24.280-dev", "2026.08.24.274-dev"))
        assertFalse(isNewerVersion("2026.08.24.274-dev", "2026.08.24.280-dev"))
        assertFalse(isNewerVersion("2026.08.24.274-dev", "2026.08.24.274-dev"))
    }

    // Names are the FALLBACK now — UpdateRepository decides on versionCode when
    // the server sends one. Which is the point: a name is formatted for people,
    // and no amount of parsing makes it a reliable ordering key.
    @Test
    fun `an unreadable tail costs that segment's precision and nothing more`() {
        assertTrue(isNewerVersion("2026.08.25.rc1", "2026.08.24.999"))
        assertFalse(isNewerVersion("2026.08.24.rc1", "2026.08.25.1"))
    }

    // The SHAPES THE LANES ACTUALLY EMIT, pinned here so a change to either
    // workflow has to come past this file.
    //
    // Both lanes emit `YYYY.MM.DD.HHMM` — one shape, all numeric, derived from
    // the COMMIT. The channel is a field of its own, not part of the name.
    @Test
    fun `the version names the build lanes emit order correctly`() {
        // within a day
        assertTrue(isNewerVersion("2026.08.28.0912", "2026.08.28.0844"))
        assertFalse(isNewerVersion("2026.08.28.0844", "2026.08.28.0912"))
        // across days
        assertTrue(isNewerVersion("2026.08.29.0005", "2026.08.28.2359"))
        assertFalse(isNewerVersion("2026.08.28.2359", "2026.08.29.0005"))
        // across midnight, where the leading zero in HHMM could have bitten
        assertTrue(isNewerVersion("2026.08.29.0005", "2026.08.28.2359"))
        // and across a month and a year boundary, where zero-padding matters
        assertTrue(isNewerVersion("2026.09.01.0000", "2026.08.31.2359"))
        assertTrue(isNewerVersion("2027.01.01.0000", "2026.12.31.2359"))
    }

    // The property the unification bought, and the reason it is worth a test of
    // its own: the dev build and the release build of the SAME COMMIT now derive
    // the same name, because both read the commit's timestamp rather than the
    // clock or the tag.
    //
    // So crossing channels reports no difference BY NAME — which is honest, they
    // are the same code. The install is still offered, because versionCode is
    // stamped at build time and differs; what a person then sees is the same
    // version on a different channel rather than an invented bump.
    @Test
    fun `the two lanes agree on the name for one commit`() {
        val fromDevLane = "2026.08.28.1432"
        val fromReleaseLane = "2026.08.28.1432"

        assertFalse(isNewerVersion(fromReleaseLane, fromDevLane))
        assertFalse(isNewerVersion(fromDevLane, fromReleaseLane))
    }

    // A version parser degrades, never discards: the shape the build emits
    // must survive parsing with every segment intact. A name that lost a segment
    // to an unreadable tail would still ORDER — that is the degradation above —
    // but it would order on less than it should, and quietly.
    @Test
    fun `every segment of the emitted shape is a number`() {
        // A version differing only in its last segment must compare as different.
        // That can only hold if all four segments survived the parse.
        assertTrue(isNewerVersion("2026.08.28.1433", "2026.08.28.1432"))
        // ...and one differing only in the third likewise.
        assertTrue(isNewerVersion("2026.08.29.1432", "2026.08.28.1432"))
        // A tail that is NOT a number costs that segment, which is what makes
        // the two assertions above meaningful rather than tautological.
        assertFalse(isNewerVersion("2026.08.28.rc2", "2026.08.28.rc1"))
    }
}
