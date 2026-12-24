package com.gongshui.timerrootassistant.root

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The catalogues are plain data, so their matching rules can be tested on the
 * JVM without a device.  Every rule here is one the flow relies on: a wrong
 * answer either rejects a supported phone or runs an offset table built for
 * another build.
 */
class CatalogueTest {

    @Test
    fun ghostLockProfileIsFoundByExactKernel() {
        val release = GsGhostLockCatalogue.profiles.first().release
        assertEquals(release, GsGhostLockCatalogue.byKernel(release)?.release)
        // uname -r comes back trimmed, but surrounding blanks must not break it.
        assertEquals(release, GsGhostLockCatalogue.byKernel("  $release  ")?.release)
    }

    @Test
    fun ghostLockProfileIsNotFoundForAnotherBuild() {
        assertNull(GsGhostLockCatalogue.byKernel("6.6.89-android15-8-000000000000-ab00000000-4k"))
        assertNull(GsGhostLockCatalogue.byKernel(""))
    }

    @Test
    fun sameFamilyListsTheBundledBuildsOfThatKernelLine() {
        val family = GsGhostLockCatalogue.profiles
            .map { it.release.substringBefore("-android") }
            .groupingBy { it }
            .eachCount()
            .filterValues { it > 1 }
            .keys
            .first()
        val sample = GsGhostLockCatalogue.profiles.first { it.release.startsWith("$family-") }
        val near = GsGhostLockCatalogue.sameFamily(sample.release)
        assertTrue(near.size > 1)
        assertTrue(near.all { it.release.startsWith("$family-") })
        assertTrue(GsGhostLockCatalogue.sameFamily("99.99.99-android99-1-g0-ab0").isEmpty())
        assertTrue(GsGhostLockCatalogue.sameFamily("").isEmpty())
    }

    @Test
    fun deviceCatalogueMatchesTheOwnChainByModelAndKernel() {
        val profile = GsDeviceCatalogue.match(
            model = "iQOO Pad2",
            device = "iPA2453",
            product = "DPD2345",
            fingerprint = "vivo/iPA2453/DPD2345:16/...",
            kernel = "6.1.172-android14-11-maybe-dirty",
        )
        assertEquals(GsDeviceCatalogue.iqooPad2.id, profile?.id)
    }

    @Test
    fun deviceCatalogueFallsBackToTheKernelForTheGhostLockChain() {
        val release = GsGhostLockCatalogue.profiles.first().release
        val profile = GsDeviceCatalogue.match(
            model = "V2408A",
            device = "PD2408",
            product = "PD2408",
            fingerprint = "unknown",
            kernel = release,
        )
        assertEquals(GsDeviceCatalogue.ghostLock.id, profile?.id)
    }

    @Test
    fun deviceCatalogueDoesNotFallBackForAnUnknownKernel() {
        assertNull(
            GsDeviceCatalogue.match(
                model = "V2408A",
                device = "PD2408",
                product = "PD2408",
                fingerprint = "unknown",
                kernel = "6.6.89-android15-8-000000000000-ab00000000-4k",
            )
        )
    }

    @Test
    fun supportCatalogueFindsTheVerifiedOwnChain() {
        val entry = GsSupportCatalogue.match(
            model = "iQOO Pad2",
            device = "iPA2453",
            fingerprint = "vivo/iPA2453/DPD2345:16/...",
            buildId = "BP2A.250605.031",
            kernel = "6.1.172-android14-11-maybe-dirty",
        )
        assertEquals(GsSupportLevel.Verified, entry?.level)
        assertEquals("本机链", entry?.family)
    }

    @Test
    fun supportCatalogueFindsAGhostLockDeviceByKernelAndName() {
        val profile = GsGhostLockCatalogue.profiles.first { it.devices.isNotEmpty() }
        val device = profile.devices.first()
        val entry = GsSupportCatalogue.match(
            model = device,
            device = device,
            fingerprint = device,
            buildId = "BP2A.250605.031",
            kernel = profile.release,
        )
        assertNotNull(entry)
        assertEquals(GsSupportLevel.Community, entry?.level)
    }

    @Test
    fun supportCatalogueSummaryAddsUpToItsRows() {
        val parts = GsSupportCatalogue.summary().split(" · ")
        assertEquals(4, parts.size)
        val sum = parts.sumOf { it.substringBefore(' ').toInt() }
        assertEquals(GsSupportCatalogue.entries.size, sum)
    }

    @Test
    fun everyDeviceChoicePointsAtAProfile() {
        val ids = mutableSetOf<String>()
        GsDeviceChoices.groups.forEach { group ->
            group.choices.forEach { choice ->
                assertTrue("duplicate choice id ${choice.id}", ids.add(choice.id))
                assertNotNull(
                    "choice ${choice.id} has no profile",
                    GsDeviceCatalogue.byId(choice.profileId),
                )
            }
        }
        assertTrue(ids.isNotEmpty())
    }

    @Test
    fun everyBundledGhostLockProfileHasADeviceRowAndAnAsset() {
        assertTrue(GsGhostLockCatalogue.profiles.isNotEmpty())
        GsGhostLockCatalogue.profiles.forEach { profile ->
            assertTrue("profile ${profile.release} lists no device", profile.devices.isNotEmpty())
            assertEquals("payload/profiles/${profile.release}.bin", profile.asset)
        }
    }

    @Test
    fun supportCatalogueFallsBackToTheKernelWhenTheModelIsACode() {
        // Vendors put codes in ro.product.model; a bundled kernel is still a
        // supported kernel even when no row's name is contained in that code.
        val release = GsGhostLockCatalogue.profiles.first().release
        val entry = GsSupportCatalogue.match(
            model = "V9999X",
            device = "unknown",
            fingerprint = "unknown",
            buildId = "BP2A.250605.031",
            kernel = release,
        )
        assertEquals(GsSupportLevel.Community, entry?.level)
        assertEquals("内核链", entry?.family)
    }

    @Test
    fun supportCatalogueKernelFallbackDoesNotAnswerForAnUnknownKernel() {
        assertNull(
            GsSupportCatalogue.match(
                model = "V9999X",
                device = "unknown",
                fingerprint = "unknown",
                buildId = "BP2A.250605.031",
                kernel = "6.6.89-android15-8-000000000000-ab00000000-4k",
            )
        )
    }

    @Test
    fun deviceCatalogueAcceptsAnImportedProfileForAnUnknownKernel() {
        val kernel = "6.6.89-android15-8-000000000000-ab00000000-4k"
        assertNull(GsDeviceCatalogue.match("V9999X", "unknown", "unknown", "unknown", kernel))
        assertEquals(
            GsDeviceCatalogue.ghostLock.id,
            GsDeviceCatalogue.match(
                model = "V9999X",
                device = "unknown",
                product = "unknown",
                fingerprint = "unknown",
                kernel = kernel,
                imported = true,
            )?.id,
        )
    }

    @Test
    fun payloadCatalogueIdsAreUniqueAndTheDefaultIsVerified() {
        val ids = GsPayloadCatalogue.versions.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertEquals(GsPayloadCatalogue.VERIFIED_ID, GsPayloadCatalogue.default.id)
        assertEquals(GsPayloadStatus.Verified, GsPayloadCatalogue.default.status)
        assertEquals(GsPayloadCatalogue.default, GsPayloadCatalogue.byId(-1))
        GsPayloadCatalogue.versions.forEach { version ->
            assertEquals("md5 of ${version.label}", 32, version.md5.length)
            assertEquals("asset of ${version.label}", "payload/timer_vivo${version.id}", version.asset)
        }
    }
}
