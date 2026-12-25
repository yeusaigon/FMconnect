package vn.personal.vohradio.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldablePostureClassifierTest {

    @Test
    fun directCarHeadUnit_alwaysStaysInCarCockpit_evenWhenWideOrSw600() {
        val standardHeadUnit = FoldablePostureClassifier.classify(
            WindowPostureInput(
                deviceMode = DeviceRunMode.DIRECT_HEAD_UNIT,
                isCarUiMode = false,
                screenWidthDp = 1024,
                screenHeightDp = 600,
                smallestScreenWidthDp = 600,
                rootWidthPx = 1280,
                rootHeightPx = 720
            ),
            density = 1.25f
        )
        assertEquals(UiPostureMode.CAR_HEAD_UNIT_COCKPIT, standardHeadUnit.mode)

        val automotiveFlagHeadUnit = FoldablePostureClassifier.classify(
            WindowPostureInput(
                deviceMode = DeviceRunMode.STANDALONE_PHONE,
                isCarUiMode = true,
                screenWidthDp = 800,
                screenHeightDp = 480,
                smallestScreenWidthDp = 480,
                rootWidthPx = 1024,
                rootHeightPx = 600
            ),
            density = 1.25f
        )
        assertEquals(UiPostureMode.CAR_HEAD_UNIT_COCKPIT, automotiveFlagHeadUnit.mode)
    }

    @Test
    fun galaxyZFoldUnfolded_withVerticalHinge_alignsDualPaneOverCrease() {
        val spec = FoldablePostureClassifier.classify(
            WindowPostureInput(
                deviceMode = DeviceRunMode.STANDALONE_PHONE,
                screenWidthDp = 710,
                screenHeightDp = 830,
                smallestScreenWidthDp = 710,
                rootWidthPx = 1812,
                rootHeightPx = 2176,
                hasVerticalFold = true,
                foldLeftPx = 900,
                foldWidthPx = 12
            ),
            density = 2.625f
        )
        assertEquals(UiPostureMode.FOLDABLE_DUAL_PANE, spec.mode)
        assertTrue(spec.leftPaneWidthPx > 600)
        assertTrue(spec.hingeGutterWidthPx >= (20 * 2.625f).toInt())
    }

    @Test
    fun tabletOrPixelFoldUnfolded_withoutHinge_usesDualPane() {
        val spec = FoldablePostureClassifier.classify(
            WindowPostureInput(
                deviceMode = DeviceRunMode.STANDALONE_PHONE,
                screenWidthDp = 840,
                screenHeightDp = 700,
                smallestScreenWidthDp = 700,
                rootWidthPx = 2208,
                rootHeightPx = 1840
            ),
            density = 2.625f
        )
        assertEquals(UiPostureMode.FOLDABLE_DUAL_PANE, spec.mode)
        assertTrue(spec.leftPaneWidthPx > 800)
        assertTrue(spec.hingeGutterWidthPx >= (12 * 2.625f).toInt())
    }

    @Test
    fun halfOpenedHorizontalFold_triggersFlexTabletop_forBothZFoldAndZFlip() {
        val zFoldFlex = FoldablePostureClassifier.classify(
            WindowPostureInput(
                deviceMode = DeviceRunMode.STANDALONE_PHONE,
                screenWidthDp = 830,
                screenHeightDp = 710,
                smallestScreenWidthDp = 710,
                rootWidthPx = 2176,
                rootHeightPx = 1812,
                hasHorizontalHalfOpenFold = true,
                foldTopPx = 900,
                foldHeightPx = 10
            ),
            density = 2.625f
        )
        assertEquals(UiPostureMode.FOLDABLE_FLEX_TABLETOP, zFoldFlex.mode)
        assertTrue(zFoldFlex.flexTopHeightPx in 616..1015)
        assertTrue(zFoldFlex.flexHingeHeightPx >= (20 * 2.625f).toInt())

        val zFlipFlex = FoldablePostureClassifier.classify(
            WindowPostureInput(
                deviceMode = DeviceRunMode.STANDALONE_PHONE,
                screenWidthDp = 412,
                screenHeightDp = 890,
                smallestScreenWidthDp = 412,
                rootWidthPx = 1080,
                rootHeightPx = 2640,
                hasHorizontalHalfOpenFold = true,
                foldTopPx = 1320,
                foldHeightPx = 0
            ),
            density = 2.625f
        )
        assertEquals(UiPostureMode.FOLDABLE_FLEX_TABLETOP, zFlipFlex.mode)
        assertTrue(zFlipFlex.flexTopHeightPx in 897..1478)
    }

    @Test
    fun rotatedPhoneLandscape_triggersPhoneLandscapeCockpit_notCarHeadUnit() {
        val phoneLand = FoldablePostureClassifier.classify(
            WindowPostureInput(
                deviceMode = DeviceRunMode.STANDALONE_PHONE,
                screenWidthDp = 850,
                screenHeightDp = 390,
                smallestScreenWidthDp = 390,
                rootWidthPx = 2340,
                rootHeightPx = 1080
            ),
            density = 2.75f
        )
        assertEquals(UiPostureMode.PHONE_LANDSCAPE, phoneLand.mode)
        assertTrue(phoneLand.leftPaneWidthPx > 1000)

        val autoWifiPhone = FoldablePostureClassifier.classify(
            WindowPostureInput(
                deviceMode = DeviceRunMode.ANDROID_AUTO_PROJECTION,
                screenWidthDp = 850,
                screenHeightDp = 390,
                smallestScreenWidthDp = 390,
                rootWidthPx = 2340,
                rootHeightPx = 1080
            ),
            density = 2.75f
        )
        assertEquals(UiPostureMode.PHONE_LANDSCAPE, autoWifiPhone.mode)
    }

    @Test
    fun portraitPhoneAndCoverScreen_stayPhonePortrait() {
        val standardPhone = FoldablePostureClassifier.classify(
            WindowPostureInput(
                screenWidthDp = 390,
                screenHeightDp = 844,
                smallestScreenWidthDp = 390
            )
        )
        assertEquals(UiPostureMode.PHONE_PORTRAIT, standardPhone.mode)

        val zFoldCoverScreen = FoldablePostureClassifier.classify(
            WindowPostureInput(
                screenWidthDp = 320,
                screenHeightDp = 840,
                smallestScreenWidthDp = 320
            )
        )
        assertEquals(UiPostureMode.PHONE_PORTRAIT, zFoldCoverScreen.mode)
    }

    @Test
    fun userTogglesDisableEachAdaptivePostureCleanly() {
        val disabledDual = FoldablePostureClassifier.classify(
            WindowPostureInput(
                screenWidthDp = 710,
                screenHeightDp = 830,
                smallestScreenWidthDp = 710,
                hasVerticalFold = true,
                dualPaneEnabled = false
            )
        )
        assertEquals(UiPostureMode.PHONE_PORTRAIT, disabledDual.mode)

        val disabledFlex = FoldablePostureClassifier.classify(
            WindowPostureInput(
                screenWidthDp = 830,
                screenHeightDp = 710,
                smallestScreenWidthDp = 710,
                rootWidthPx = 2176,
                rootHeightPx = 1812,
                hasHorizontalHalfOpenFold = true,
                flexTabletopEnabled = false,
                dualPaneEnabled = true
            )
        )
        assertEquals(UiPostureMode.FOLDABLE_DUAL_PANE, disabledFlex.mode)

        val disabledLandscape = FoldablePostureClassifier.classify(
            WindowPostureInput(
                screenWidthDp = 850,
                screenHeightDp = 390,
                smallestScreenWidthDp = 390,
                phoneLandscapeEnabled = false
            )
        )
        assertEquals(UiPostureMode.PHONE_PORTRAIT, disabledLandscape.mode)
    }

    @Test
    fun displayProfileOverride_distinguishesCarHeadUnitAndTabletCleanly() {
        val forcedCarOnUnusualRom = FoldablePostureClassifier.classify(
            WindowPostureInput(
                deviceMode = DeviceRunMode.STANDALONE_PHONE,
                screenWidthDp = 900,
                screenHeightDp = 540,
                smallestScreenWidthDp = 540,
                rootWidthPx = 1350,
                rootHeightPx = 810,
                displayProfileOverride = "car"
            ),
            density = 1.5f
        )
        assertEquals(UiPostureMode.CAR_HEAD_UNIT_COCKPIT, forcedCarOnUnusualRom.mode)

        val forcedTabletOnWideCarDisplay = FoldablePostureClassifier.classify(
            WindowPostureInput(
                deviceMode = DeviceRunMode.DIRECT_HEAD_UNIT,
                screenWidthDp = 1280,
                screenHeightDp = 800,
                smallestScreenWidthDp = 800,
                rootWidthPx = 1920,
                rootHeightPx = 1200,
                displayProfileOverride = "tablet"
            ),
            density = 1.5f
        )
        assertEquals(UiPostureMode.FOLDABLE_DUAL_PANE, forcedTabletOnWideCarDisplay.mode)
    }

    @Test
    fun displayLabels_coverAllPosturesInBothLanguages() {
        for (mode in UiPostureMode.values()) {
            assertTrue(FoldablePostureClassifier.displayLabel(mode, english = false).isNotBlank())
            assertTrue(FoldablePostureClassifier.displayLabel(mode, english = true).isNotBlank())
        }
    }
}
