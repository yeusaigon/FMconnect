package vn.personal.vohradio.data

/**
 * Adaptive display posture classification for FM Connect v30.0 (Build 30).
 * Keeps [CAR_HEAD_UNIT_COCKPIT] 100% isolated from foldable & phone landscape layouts
 * so existing Android car head-units keep their beloved 18-channel Cockpit untouched.
 */
enum class UiPostureMode {
    PHONE_PORTRAIT,
    PHONE_LANDSCAPE,
    FOLDABLE_DUAL_PANE,
    FOLDABLE_FLEX_TABLETOP,
    CAR_HEAD_UNIT_COCKPIT
}

data class WindowPostureInput(
    val deviceMode: DeviceRunMode = DeviceRunMode.STANDALONE_PHONE,
    val isCarUiMode: Boolean = false,
    val screenWidthDp: Int = 390,
    val screenHeightDp: Int = 844,
    val smallestScreenWidthDp: Int = 390,
    val rootWidthPx: Int = 1080,
    val rootHeightPx: Int = 2340,
    val hasVerticalFold: Boolean = false,
    val hasHorizontalHalfOpenFold: Boolean = false,
    val foldLeftPx: Int = 0,
    val foldTopPx: Int = 0,
    val foldWidthPx: Int = 0,
    val foldHeightPx: Int = 0,
    val dualPaneEnabled: Boolean = true,
    val flexTabletopEnabled: Boolean = true,
    val phoneLandscapeEnabled: Boolean = true,
    val displayProfileOverride: String = "auto"
)

data class PostureLayoutSpec(
    val mode: UiPostureMode,
    val leftPaneWidthPx: Int = 0,
    val hingeGutterWidthPx: Int = 0,
    val flexTopHeightPx: Int = 0,
    val flexHingeHeightPx: Int = 0
)

object FoldablePostureClassifier {

    /**
     * Pure deterministic posture classifier covering:
     * 1. Direct Android Car Head-Units -> [UiPostureMode.CAR_HEAD_UNIT_COCKPIT]
     * 2. Half-opened horizontal foldable -> [UiPostureMode.FOLDABLE_FLEX_TABLETOP]
     * 3. Unfolded Z Fold / Pixel Fold / Oppo Find N / Tablet -> [UiPostureMode.FOLDABLE_DUAL_PANE]
     * 4. Rotated smartphone (car vent mount, h < 520dp, w > h) -> [UiPostureMode.PHONE_LANDSCAPE]
     * 5. Standard portrait phone / folded Cover Screen -> [UiPostureMode.PHONE_PORTRAIT]
     */
    fun classify(input: WindowPostureInput, density: Float = 2.75f): PostureLayoutSpec {
        val isLandscape = input.screenWidthDp > input.screenHeightDp
        val dpToPx: (Int) -> Int = { dpVal -> (dpVal * density).toInt().coerceAtLeast(1) }

        // 0. Explicit user display-profile override ("car" vs "tablet") for exotic head-units / custom DPIs
        if (input.displayProfileOverride == "car") {
            return if (isLandscape && (input.screenWidthDp >= 500 || input.isCarUiMode)) {
                PostureLayoutSpec(UiPostureMode.CAR_HEAD_UNIT_COCKPIT)
            } else {
                PostureLayoutSpec(UiPostureMode.PHONE_PORTRAIT)
            }
        }

        // 1. Direct Car Head-Units ALWAYS keep their dedicated 18-channel Cockpit in landscape
        if (input.displayProfileOverride != "tablet" &&
            (input.deviceMode == DeviceRunMode.DIRECT_HEAD_UNIT || input.isCarUiMode)
        ) {
            return if (isLandscape && (input.screenWidthDp >= 500 || input.isCarUiMode)) {
                PostureLayoutSpec(UiPostureMode.CAR_HEAD_UNIT_COCKPIT)
            } else {
                PostureLayoutSpec(UiPostureMode.PHONE_PORTRAIT)
            }
        }

        // 2. Half-opened horizontal L-shape Foldable (Flex Tabletop Mode on desk or dashboard)
        if (input.flexTabletopEnabled &&
            input.hasHorizontalHalfOpenFold &&
            input.rootHeightPx > 0
        ) {
            val minGutter = dpToPx(20)
            val rawTop = if (input.foldTopPx > 0) input.foldTopPx else input.rootHeightPx / 2
            val hingeH = maxOf(input.foldHeightPx, minGutter)
            val clampedTop = rawTop.coerceIn((input.rootHeightPx * 0.34f).toInt(), (input.rootHeightPx * 0.56f).toInt())
            return PostureLayoutSpec(
                mode = UiPostureMode.FOLDABLE_FLEX_TABLETOP,
                flexTopHeightPx = clampedTop,
                flexHingeHeightPx = hingeH
            )
        }

        // 3. Unfolded Foldable (Galaxy Z Fold ~710x830, Pixel Fold ~840x700) or Tablet (sw >= 600dp)
        val isLargeOrFoldableUnfolded = (input.hasVerticalFold && input.screenWidthDp >= 560) ||
            (input.smallestScreenWidthDp >= 600 && input.screenWidthDp >= 600)

        if (input.dualPaneEnabled && isLargeOrFoldableUnfolded) {
            val railW = dpToPx(64)
            val usableW = (input.rootWidthPx - railW).coerceAtLeast(dpToPx(420))
            val minGutter = if (input.hasVerticalFold) dpToPx(20) else dpToPx(12)
            val gutterW = maxOf(input.foldWidthPx, minGutter)
            val leftW = if (input.hasVerticalFold && input.foldLeftPx > railW + dpToPx(220)) {
                // Align gutter directly over the physical vertical crease so zero cards bend!
                (input.foldLeftPx - railW).coerceIn(
                    (usableW * 0.40f).toInt(),
                    (usableW * 0.54f).toInt()
                )
            } else {
                ((usableW - gutterW) * 0.48f).toInt()
            }
            return PostureLayoutSpec(
                mode = UiPostureMode.FOLDABLE_DUAL_PANE,
                leftPaneWidthPx = leftW,
                hingeGutterWidthPx = gutterW
            )
        }

        // 4. Rotated Smartphone Landscape (e.g. 20:9 car vent mount: widthDp >= 560, heightDp < 600)
        if (input.phoneLandscapeEnabled &&
            isLandscape &&
            input.screenWidthDp >= 560 &&
            input.screenHeightDp < 600
        ) {
            val railW = dpToPx(56)
            val usableW = (input.rootWidthPx - railW).coerceAtLeast(dpToPx(400))
            val gutterW = dpToPx(8)
            val leftW = ((usableW - gutterW) * 0.57f).toInt()
            return PostureLayoutSpec(
                mode = UiPostureMode.PHONE_LANDSCAPE,
                leftPaneWidthPx = leftW,
                hingeGutterWidthPx = gutterW
            )
        }

        // 5. Standard Phone Portrait or Narrow Folded Cover Screen
        return PostureLayoutSpec(UiPostureMode.PHONE_PORTRAIT)
    }

    fun displayLabel(mode: UiPostureMode, english: Boolean): String = when (mode) {
        UiPostureMode.FOLDABLE_DUAL_PANE -> if (english) "Foldable / Tablet Dual-Pane" else "Mở bung 2 khung (Màn gập / Tablet)"
        UiPostureMode.FOLDABLE_FLEX_TABLETOP -> if (english) "Flex Tabletop Mode (L-Shape)" else "Gập chữ L đặt bàn / táp-lô (Flex)"
        UiPostureMode.PHONE_LANDSCAPE -> if (english) "Phone Landscape Cockpit" else "Điện thoại xoay ngang"
        UiPostureMode.CAR_HEAD_UNIT_COCKPIT -> if (english) "Android Car Head-Unit (18-Ch)" else "Đầu Android ô tô (Cockpit 18 kênh)"
        UiPostureMode.PHONE_PORTRAIT -> if (english) "Phone / Cover Screen Portrait" else "Điện thoại dọc / Màn hình ngoài"
    }
}
