package vn.personal.vohradio.ui

import android.app.DatePickerDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.TooltipCompat
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import vn.personal.vohradio.R
import vn.personal.vohradio.data.DriverEmergencyCatalog
import vn.personal.vohradio.data.DriverMapsHelper
import vn.personal.vohradio.data.DriverToolsRepository
import vn.personal.vohradio.data.MorningWeatherService
import vn.personal.vohradio.data.VehicleCareEvaluator
import vn.personal.vohradio.data.VehicleCareInfo
import vn.personal.vohradio.service.VehicleReminderNotifier
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.Executor

/**
 * Modular UI dialogs & card builders for FM Connect v32.0 driver utilities:
 * - "Im lặng để ngủ" (Quiet Cabin Mode)
 * - Vehicle Expiry Reminder Book + System Notification + Test button
 * - 100% Offline Emergency & Expressway Hotlines + Live GPS Coordinates
 * - 1-Tap Google Maps "Về Nhà / Đi Làm" configuration & launcher
 * - Morning Greeting Weather (Open-Meteo, zero API key) + Test Voice
 * Keeping these inside a dedicated helper keeps activity_main.xml at 253 IDs (<254 JVM limit).
 */
object DriverToolsUiHelper {

    private fun dp(ctx: Context, v: Int): Int = (v * ctx.resources.displayMetrics.density).toInt()

    fun launchMapsNavigation(context: Context, rawDest: String, label: String) {
        val navUri = DriverMapsHelper.buildNavigationUri(rawDest)
        if (navUri == null) {
            Toast.makeText(context, "Chưa thiết lập địa chỉ $label", Toast.LENGTH_SHORT).show()
            return
        }
        val mapsIntent = Intent(Intent.ACTION_VIEW, Uri.parse(navUri)).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(mapsIntent)
            return
        } catch (_: Exception) { }

        val fallbackUrl = DriverMapsHelper.buildWebFallbackUrl(rawDest) ?: return
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        } catch (_: Exception) {
            Toast.makeText(context, "Không mở được Google Maps trên thiết bị này", Toast.LENGTH_SHORT).show()
        }
    }

    fun dialPhone(context: Context, rawPhone: String) {
        val clean = DriverEmergencyCatalog.sanitizePhoneForDial(rawPhone)
        if (clean.isEmpty()) return
        try {
            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean")))
        } catch (_: Exception) {
            Toast.makeText(context, "Thiết bị không hỗ trợ gọi điện: $clean", Toast.LENGTH_SHORT).show()
        }
    }

    fun makeQuietIconButton(
        context: Context,
        active: Boolean,
        english: Boolean,
        sizeDp: Int = 32,
        onToggle: () -> Unit
    ): ImageButton {
        val explain = if (english) {
            "Quiet Sleep: 50% volume, EQ Night, mute voice prompts & warm screen dim"
        } else {
            "Im lặng để ngủ: Hạ 50% âm lượng, bật EQ đêm, tắt giọng đọc & dịu mắt"
        }
        return ImageButton(context).apply {
            val px = dp(context, sizeDp)
            layoutParams = LinearLayout.LayoutParams(px, px)
            setImageResource(R.drawable.ic_quiet_moon)
            val pad = dp(context, if (sizeDp <= 32) 7 else 8)
            setPadding(pad, pad, pad, pad)
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            contentDescription = explain
            TooltipCompat.setTooltipText(this, explain)
            styleQuietIconButton(context, this, active, sizeDp)
            setOnClickListener { onToggle() }
            setOnLongClickListener {
                Toast.makeText(context, explain, Toast.LENGTH_LONG).show()
                true
            }
        }
    }

    fun styleQuietIconButton(context: Context, btn: ImageButton, active: Boolean, sizeDp: Int = 32) {
        val bgHex = if (active) "#4C1D95" else "#1E293B"
        val strokeHex = if (active) "#C084FC" else "#475569"
        val tintHex = if (active) "#F3E8FF" else "#CBD5E1"
        btn.background = GradientDrawable().apply {
            setColor(Color.parseColor(bgHex))
            setStroke(dp(context, 1), Color.parseColor(strokeHex))
            cornerRadius = dp(context, sizeDp).toFloat()
        }
        btn.setColorFilter(Color.parseColor(tintHex))
    }

    fun makeActionPill(
        context: Context,
        label: String,
        active: Boolean,
        compact: Boolean = false,
        onClick: () -> Unit
    ): TextView {
        val bgHex = if (active) "#4C1D95" else "#1E293B"
        val strokeHex = if (active) "#C084FC" else "#475569"
        val textHex = if (active) "#F3E8FF" else "#E2E8F0"
        return TextView(context).apply {
            text = label
            textSize = if (compact) 10.5f else 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(Color.parseColor(textHex))
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgHex))
                setStroke(dp(context, 1), Color.parseColor(strokeHex))
                cornerRadius = dp(context, 999).toFloat()
            }
            setPadding(dp(context, if (compact) 9 else 11), dp(context, 5), dp(context, if (compact) 9 else 11), dp(context, 5))
            setOnClickListener { onClick() }
        }
    }

    fun showVehicleCareDialog(
        context: Context,
        toolsRepo: DriverToolsRepository,
        english: Boolean,
        ensureNotifPermission: (onGranted: () -> Unit) -> Unit,
        onSaved: () -> Unit
    ) {
        val info = toolsRepo.loadVehicleCare()
        var inspectionDate = info.inspectionDate
        var insuranceDate = info.insuranceDate
        var oilDate = info.oilServiceDate
        var warnDays = info.warnDaysBefore

        val scroll = ScrollView(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 20), dp(context, 10), dp(context, 20), dp(context, 8))
        }
        scroll.addView(root)

        val statusTv = TextView(context).apply {
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.fm_accent_cyan))
            setPadding(0, 0, 0, dp(context, 10))
        }
        fun refreshStatus() {
            val tmp = VehicleCareInfo(
                plateLabel = "",
                inspectionDate = inspectionDate,
                insuranceDate = insuranceDate,
                oilServiceDate = oilDate,
                warnDaysBefore = warnDays
            )
            val due = VehicleCareEvaluator.findDueItems(tmp)
            statusTv.text = when {
                due.isNotEmpty() -> "⚠ ${VehicleCareEvaluator.buildReminderSummary(tmp, due, english)}"
                inspectionDate.isBlank() && insuranceDate.isBlank() && oilDate.isBlank() ->
                    if (english) "Set expiry dates below to receive offline reminders." else "Nhập ngày hết hạn bên dưới để app tự nhắc (100% offline)."
                else -> if (english) "All tracked items are outside the ${warnDays}-day window." else "Các mốc xe đều còn an toàn (> $warnDays ngày)."
            }
        }
        root.addView(statusTv)

        val etPlate = makeStyledInput(context, if (english) "Plate / Car model (e.g. XL7)" else "Biển số / Dòng xe (vd: 51K-123.45 · XL7)", info.plateLabel)
        root.addView(etPlate)

        fun addDatePickerRow(title: String, currentIso: () -> String, onPicked: (String) -> Unit) {
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(context, 10) }
            }
            val labelCol = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            labelCol.addView(TextView(context).apply {
                text = title
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(ContextCompat.getColor(context, R.color.fm_text_primary))
            })
            val valueTv = TextView(context).apply {
                text = currentIso().takeIf { it.isNotBlank() }?.let { iso ->
                    val d = VehicleCareEvaluator.parseDaysUntil(iso)
                    val disp = VehicleCareEvaluator.formatDisplayDate(iso)
                    if (d != null) "$disp (${if (d < 0) "quá hạn ${-d}d" else "còn ${d}d"})" else disp
                } ?: if (english) "Not set" else "Chưa đặt"
                textSize = 11.5f
                setTextColor(ContextCompat.getColor(context, R.color.fm_text_secondary))
            }
            labelCol.addView(valueTv)

            val btnPick = MaterialButton(context).apply {
                text = if (english) "Pick" else "Chọn ngày"
                textSize = 11.5f
                minWidth = 0
                setOnClickListener {
                    val cal = Calendar.getInstance()
                    val parts = currentIso().split("-")
                    if (parts.size == 3) {
                        val y = parts[0].toIntOrNull()
                        val m = parts[1].toIntOrNull()
                        val d = parts[2].toIntOrNull()
                        if (y != null && m != null && d != null) cal.set(y, m - 1, d)
                    }
                    DatePickerDialog(
                        context,
                        { _, year, month, dayOfMonth ->
                            val iso = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
                            onPicked(iso)
                            val rem = VehicleCareEvaluator.parseDaysUntil(iso)
                            val disp = VehicleCareEvaluator.formatDisplayDate(iso)
                            valueTv.text = if (rem != null) "$disp (${if (rem < 0) "quá hạn ${-rem}d" else "còn ${rem}d"})" else disp
                            refreshStatus()
                        },
                        cal.get(Calendar.YEAR),
                        cal.get(Calendar.MONTH),
                        cal.get(Calendar.DAY_OF_MONTH)
                    ).show()
                }
            }
            val btnClear = TextView(context).apply {
                text = "✕"
                textSize = 14f
                setTextColor(ContextCompat.getColor(context, R.color.fm_text_secondary))
                setPadding(dp(context, 10), dp(context, 6), dp(context, 4), dp(context, 6))
                setOnClickListener {
                    onPicked("")
                    valueTv.text = if (english) "Not set" else "Chưa đặt"
                    refreshStatus()
                }
            }
            row.addView(labelCol)
            row.addView(btnPick)
            row.addView(btnClear)
            root.addView(row)
        }

        addDatePickerRow(
            if (english) "Inspection Expiry" else "Hạn Đăng kiểm",
            { inspectionDate },
            { inspectionDate = it }
        )
        addDatePickerRow(
            if (english) "Mandatory Insurance" else "Hạn Bảo hiểm TNDS",
            { insuranceDate },
            { insuranceDate = it }
        )
        addDatePickerRow(
            if (english) "Next Oil / Service Date" else "Ngày thay nhớt / Bảo dưỡng",
            { oilDate },
            { oilDate = it }
        )

        val etOdo = makeStyledInput(
            context,
            if (english) "Odo note (e.g. 45,000 km)" else "Ghi chú mốc km (vd: thay nhớt 45.000 km)",
            info.oilServiceOdoNote
        ).apply {
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(context, 10)
        }
        root.addView(etOdo)

        val warnLabel = TextView(context).apply {
            text = if (english) "Remind before: $warnDays days" else "Nhắc trước khi hết hạn: $warnDays ngày"
            textSize = 12.5f
            setTextColor(ContextCompat.getColor(context, R.color.fm_text_primary))
            setPadding(0, dp(context, 12), 0, dp(context, 4))
        }
        root.addView(warnLabel)

        val warnRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val dayButtons = mutableMapOf<Int, MaterialButton>()
        listOf(7, 15, 30).forEach { days ->
            val btn = MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = if (english) "${days}d" else "$days ngày"
                textSize = 11.5f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (days != 7) marginStart = dp(context, 6)
                }
                setOnClickListener {
                    warnDays = days
                    warnLabel.text = if (english) "Remind before: $warnDays days" else "Nhắc trước khi hết hạn: $warnDays ngày"
                    dayButtons.forEach { (d, b) ->
                        b.isSelected = d == warnDays
                        b.alpha = if (d == warnDays) 1f else 0.65f
                    }
                    refreshStatus()
                }
            }
            btn.alpha = if (days == warnDays) 1f else 0.65f
            dayButtons[days] = btn
            warnRow.addView(btn)
        }
        root.addView(warnRow)

        val swRemind = MaterialSwitch(context).apply {
            text = if (english) "Enable reminder notifications" else "Bật thông báo nhắc hạn xe"
            isChecked = info.remindersEnabled
            setPadding(0, dp(context, 10), 0, dp(context, 2))
            setOnCheckedChangeListener { _, checked ->
                if (checked && !VehicleReminderNotifier.hasNotificationPermission(context)) {
                    ensureNotifPermission { }
                }
            }
        }
        root.addView(swRemind)

        val btnTestNotif = MaterialButton(context).apply {
            text = if (english) "Test notification now" else "Test thông báo ngay"
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 6) }
            setOnClickListener {
                // Save latest edits first so test notification reflects them
                toolsRepo.saveVehicleCare(
                    VehicleCareInfo(
                        plateLabel = etPlate.text?.toString().orEmpty(),
                        inspectionDate = inspectionDate,
                        insuranceDate = insuranceDate,
                        oilServiceDate = oilDate,
                        oilServiceOdoNote = etOdo.text?.toString().orEmpty(),
                        warnDaysBefore = warnDays,
                        remindersEnabled = swRemind.isChecked,
                        lastNotifiedDate = info.lastNotifiedDate
                    )
                )
                ensureNotifPermission {
                    val sent = VehicleReminderNotifier.sendTestNotification(context, english)
                    Toast.makeText(
                        context,
                        if (sent) {
                            if (english) "Test notification sent! Check status bar." else "Đã gửi thông báo thử! Kiểm tra thanh thông báo."
                        } else {
                            if (english) "Notification permission denied." else "Chưa được cấp quyền thông báo."
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        root.addView(btnTestNotif)
        refreshStatus()

        MaterialAlertDialogBuilder(context)
            .setTitle(if (english) "Vehicle Expiry Book" else "Sổ Nhắc Hạn Xe (Offline)")
            .setView(scroll)
            .setNegativeButton(if (english) "Cancel" else "Hủy", null)
            .setPositiveButton(if (english) "Save" else "Lưu") { _, _ ->
                toolsRepo.saveVehicleCare(
                    VehicleCareInfo(
                        plateLabel = etPlate.text?.toString().orEmpty(),
                        inspectionDate = inspectionDate,
                        insuranceDate = insuranceDate,
                        oilServiceDate = oilDate,
                        oilServiceOdoNote = etOdo.text?.toString().orEmpty(),
                        warnDaysBefore = warnDays,
                        remindersEnabled = swRemind.isChecked,
                        lastNotifiedDate = ""
                    )
                )
                onSaved()
                Toast.makeText(context, if (english) "Vehicle reminders saved" else "Đã lưu sổ nhắc hạn xe", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    fun showEmergencyDialog(
        context: Context,
        toolsRepo: DriverToolsRepository,
        english: Boolean,
        currentCoords: Pair<Double, Double>?,
        onSaved: () -> Unit
    ) {
        val scroll = ScrollView(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 18), dp(context, 10), dp(context, 18), dp(context, 10))
        }
        scroll.addView(root)

        // GPS Coordinates Card
        val gpsCard = MaterialCardView(context).apply {
            radius = dp(context, 14).toFloat()
            setCardBackgroundColor(ContextCompat.getColor(context, R.color.fm_seg_track))
            strokeWidth = 0
        }
        val gpsCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 12), dp(context, 10), dp(context, 12), dp(context, 10))
        }
        gpsCol.addView(TextView(context).apply {
            text = if (english) "CURRENT GPS COORDINATES" else "TỌA ĐỘ GPS HIỆN TẠI"
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.fm_accent_cyan))
        })
        val coordText = if (currentCoords != null) {
            String.format(Locale.US, "%.6f, %.6f", currentCoords.first, currentCoords.second)
        } else {
            if (english) "Enable GPS HUD / Location permission to read live coordinates." else "Bật GPS (hoặc cấp quyền vị trí) để đọc tọa độ cứu hộ."
        }
        gpsCol.addView(TextView(context).apply {
            text = coordText
            textSize = if (currentCoords != null) 16f else 12f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.fm_text_primary))
            setPadding(0, dp(context, 4), 0, dp(context, 6))
        })
        if (currentCoords != null) {
            val btnRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
            val shareBody = DriverMapsHelper.buildCoordinateShareText(currentCoords.first, currentCoords.second, english)
            btnRow.addView(MaterialButton(context).apply {
                text = if (english) "Copy GPS" else "Sao chép"
                textSize = 11.5f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(context, 6) }
                setOnClickListener {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("GPS", shareBody))
                    Toast.makeText(context, if (english) "Coordinates copied" else "Đã sao chép tọa độ GPS", Toast.LENGTH_SHORT).show()
                }
            })
            btnRow.addView(MaterialButton(context).apply {
                text = if (english) "Send SMS" else "Gửi SMS"
                textSize = 11.5f
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnClickListener {
                    try {
                        context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
                            putExtra("sms_body", shareBody)
                        })
                    } catch (_: Exception) {
                        Toast.makeText(context, "Không mở được ứng dụng SMS", Toast.LENGTH_SHORT).show()
                    }
                }
            })
            gpsCol.addView(btnRow)
        }
        gpsCard.addView(gpsCol)
        root.addView(gpsCard)

        // Personal Garage & Insurance Slots
        root.addView(TextView(context).apply {
            text = if (english) "YOUR SAVED HOTLINES" else "SỐ RIÊNG CỦA XE BẠN"
            textSize = 11f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.fm_text_secondary))
            setPadding(0, dp(context, 14), 0, dp(context, 6))
        })
        val etGarage = makeStyledInput(context, if (english) "Trusted garage / tow phone" else "Số cứu hộ quen / Garage", toolsRepo.getCustomGaragePhone()).apply {
            inputType = InputType.TYPE_CLASS_PHONE
        }
        val etIns = makeStyledInput(context, if (english) "Car insurance hotline" else "Số bảo hiểm thân vỏ xe", toolsRepo.getCustomInsurancePhone()).apply {
            inputType = InputType.TYPE_CLASS_PHONE
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(context, 6)
        }
        root.addView(etGarage)
        root.addView(etIns)

        val customCallRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(context, 6)
            }
        }
        customCallRow.addView(MaterialButton(context).apply {
            text = if (english) "Call Garage" else "Gọi Garage"
            textSize = 11.5f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(context, 6) }
            setOnClickListener {
                val p = etGarage.text?.toString().orEmpty()
                toolsRepo.setCustomGaragePhone(p)
                if (p.isNotBlank()) dialPhone(context, p) else Toast.makeText(context, "Nhập số garage trước", Toast.LENGTH_SHORT).show()
            }
        })
        customCallRow.addView(MaterialButton(context).apply {
            text = if (english) "Call Insurance" else "Gọi Bảo hiểm"
            textSize = 11.5f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                val p = etIns.text?.toString().orEmpty()
                toolsRepo.setCustomInsurancePhone(p)
                if (p.isNotBlank()) dialPhone(context, p) else Toast.makeText(context, "Nhập số bảo hiểm trước", Toast.LENGTH_SHORT).show()
            }
        })
        root.addView(customCallRow)

        // Official Offline Vietnam Emergency & Expressway Contacts
        var lastGroup = ""
        for (c in DriverEmergencyCatalog.officialContacts) {
            val g = if (english) c.groupEn else c.groupVi
            if (g != lastGroup) {
                lastGroup = g
                root.addView(TextView(context).apply {
                    text = g.uppercase(Locale.ROOT)
                    textSize = 10.5f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    setTextColor(ContextCompat.getColor(context, R.color.fm_text_secondary))
                    setPadding(0, dp(context, 12), 0, dp(context, 4))
                })
            }
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, dp(context, 5), 0, dp(context, 5))
            }
            val col = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            col.addView(TextView(context).apply {
                text = if (english) c.labelEn else c.labelVi
                textSize = 12.5f
                setTextColor(ContextCompat.getColor(context, R.color.fm_text_primary))
            })
            col.addView(TextView(context).apply {
                text = c.phone
                textSize = 12f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setTextColor(if (c.isUrgent) Color.parseColor("#FF453A") else ContextCompat.getColor(context, R.color.fm_accent_cyan))
            })
            val dialBtn = MaterialButton(context).apply {
                text = if (english) "Dial" else "Gọi"
                textSize = 11f
                minWidth = 0
                setOnClickListener { dialPhone(context, c.phone) }
            }
            row.addView(col)
            row.addView(dialBtn)
            root.addView(row)
        }

        MaterialAlertDialogBuilder(context)
            .setTitle(if (english) "Rescue & GPS Coordinates (Offline)" else "Cứu hộ & Tọa độ GPS (100% Offline)")
            .setView(scroll)
            .setNegativeButton(if (english) "Close" else "Đóng") { _, _ ->
                toolsRepo.setCustomGaragePhone(etGarage.text?.toString().orEmpty())
                toolsRepo.setCustomInsurancePhone(etIns.text?.toString().orEmpty())
                onSaved()
            }
            .setPositiveButton(if (english) "Save numbers" else "Lưu số riêng") { _, _ ->
                toolsRepo.setCustomGaragePhone(etGarage.text?.toString().orEmpty())
                toolsRepo.setCustomInsurancePhone(etIns.text?.toString().orEmpty())
                onSaved()
                Toast.makeText(context, if (english) "Custom hotlines saved" else "Đã lưu số cứu hộ riêng", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    fun showHomeWorkMapsDialog(
        context: Context,
        toolsRepo: DriverToolsRepository,
        english: Boolean,
        currentCoords: Pair<Double, Double>?,
        onSaved: () -> Unit
    ) {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 20), dp(context, 10), dp(context, 20), dp(context, 8))
        }
        root.addView(TextView(context).apply {
            text = if (english) {
                "Enter an address, coordinates (lat,lng), or paste a Google Maps link. Buttons appear on your driver dock for 1-tap navigation."
            } else {
                "Nhập địa chỉ, tọa độ (lat,lng) hoặc dán link Google Maps. Nút dẫn đường nhanh sẽ hiện ngay trên thanh ứng dụng lái xe."
            }
            textSize = 11.5f
            setTextColor(ContextCompat.getColor(context, R.color.fm_text_secondary))
            setPadding(0, 0, 0, dp(context, 10))
        })

        val etHome = makeStyledInput(context, if (english) "Home address / Maps link" else "Địa chỉ / link Maps Về Nhà", toolsRepo.getHomeDestination())
        val etWork = makeStyledInput(context, if (english) "Work address / Maps link" else "Địa chỉ / link Maps Đi Làm", toolsRepo.getWorkDestination()).apply {
            (layoutParams as? LinearLayout.LayoutParams)?.topMargin = dp(context, 8)
        }
        root.addView(etHome)
        val homeBtns = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        homeBtns.addView(MaterialButton(context, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            text = if (english) "Use current GPS" else "Lấy GPS hiện tại"
            textSize = 11f
            setOnClickListener {
                if (currentCoords != null) etHome.setText(String.format(Locale.US, "%.6f, %.6f", currentCoords.first, currentCoords.second))
                else Toast.makeText(context, "Chưa có tín hiệu GPS", Toast.LENGTH_SHORT).show()
            }
        })
        homeBtns.addView(MaterialButton(context, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            text = if (english) "Test Home" else "Mở thử Nhà"
            textSize = 11f
            setOnClickListener { launchMapsNavigation(context, etHome.text?.toString().orEmpty(), "Nhà") }
        })
        root.addView(homeBtns)

        root.addView(etWork)
        val workBtns = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        workBtns.addView(MaterialButton(context, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            text = if (english) "Use current GPS" else "Lấy GPS hiện tại"
            textSize = 11f
            setOnClickListener {
                if (currentCoords != null) etWork.setText(String.format(Locale.US, "%.6f, %.6f", currentCoords.first, currentCoords.second))
                else Toast.makeText(context, "Chưa có tín hiệu GPS", Toast.LENGTH_SHORT).show()
            }
        })
        workBtns.addView(MaterialButton(context, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            text = if (english) "Test Work" else "Mở thử Công ty"
            textSize = 11f
            setOnClickListener { launchMapsNavigation(context, etWork.text?.toString().orEmpty(), "Công ty") }
        })
        root.addView(workBtns)

        MaterialAlertDialogBuilder(context)
            .setTitle(if (english) "Google Maps Home / Work" else "Mở nhanh Maps Về Nhà / Đi Làm")
            .setView(root)
            .setNegativeButton(if (english) "Cancel" else "Hủy", null)
            .setPositiveButton(if (english) "Save" else "Lưu") { _, _ ->
                toolsRepo.setHomeDestination(etHome.text?.toString().orEmpty())
                toolsRepo.setWorkDestination(etWork.text?.toString().orEmpty())
                onSaved()
                Toast.makeText(context, if (english) "Saved Home/Work shortcuts" else "Đã lưu điểm đến Nhà / Công ty", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    fun showWeatherSettingsDialog(
        context: Context,
        toolsRepo: DriverToolsRepository,
        ioExecutor: Executor,
        english: Boolean,
        currentCoords: Pair<Double, Double>?,
        onTestSpeakWeather: () -> Unit,
        onSaved: () -> Unit
    ) {
        val scroll = ScrollView(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(context, 20), dp(context, 10), dp(context, 20), dp(context, 10))
        }
        scroll.addView(root)

        val swWeather = MaterialSwitch(context).apply {
            text = if (english) "Append weather to morning greeting" else "Đọc thời tiết sau lời chào buổi sáng"
            isChecked = toolsRepo.isWeatherGreetingEnabled()
        }
        root.addView(swWeather)

        val swAutoOsm = MaterialSwitch(context).apply {
            text = if (english) "Auto road speed limit (OSM estimate)" else "Tự dò tốc độ đoạn đường (OpenStreetMap)"
            isChecked = toolsRepo.isSpeedAutoOsmEnabled()
            setPadding(0, dp(context, 8), 0, dp(context, 2))
        }
        root.addView(swAutoOsm)
        root.addView(TextView(context).apply {
            text = if (english) {
                "Note: Free OSM coverage in Vietnam is partial (<20% explicit signs). Estimated limits show ~ and you must obey actual road signs."
            } else {
                "Lưu ý: Dữ liệu tốc độ OSM miễn phí ở Việt Nam mới phủ ~<20% biển báo thực tế. Số ước lượng luôn kèm dấu ~ — hãy luôn tuân thủ biển báo trên đường."
            }
            textSize = 11f
            setTextColor(Color.parseColor("#FBBF24"))
            setPadding(0, 0, 0, dp(context, 10))
        })

        val previewTv = TextView(context).apply {
            text = toolsRepo.getCachedWeatherSpeech().ifBlank {
                if (english) "Uses free Open-Meteo (no API key). Cached 3 hours." else "Dùng nguồn Open-Meteo miễn phí (không cần khóa API, lưu đệm 3 giờ)."
            }
            textSize = 12f
            setTextColor(ContextCompat.getColor(context, R.color.fm_text_secondary))
            setPadding(0, dp(context, 4), 0, dp(context, 8))
        }
        root.addView(previewTv)

        val cityLabel = TextView(context).apply {
            val curCity = DriverEmergencyCatalog.findCity(toolsRepo.getWeatherCityKey())
            text = if (english) "Fallback city (when GPS off): ${curCity.nameEn}" else "Tỉnh/TP mặc định (khi tắt GPS): ${curCity.nameVi}"
            textSize = 12.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            setTextColor(ContextCompat.getColor(context, R.color.fm_text_primary))
        }
        root.addView(cityLabel)

        var chosenCityKey = toolsRepo.getWeatherCityKey()
        val btnCity = MaterialButton(context, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = if (english) "Change fallback city" else "Chọn tỉnh / thành phố"
            setOnClickListener {
                val names = DriverEmergencyCatalog.weatherCities.map { if (english) it.nameEn else it.nameVi }.toTypedArray()
                MaterialAlertDialogBuilder(context)
                    .setTitle(if (english) "Select City" else "Chọn Tỉnh/TP")
                    .setItems(names) { _, idx ->
                        val c = DriverEmergencyCatalog.weatherCities[idx]
                        chosenCityKey = c.key
                        cityLabel.text = if (english) "Fallback city (when GPS off): ${c.nameEn}" else "Tỉnh/TP mặc định (khi tắt GPS): ${c.nameVi}"
                    }
                    .show()
            }
        }
        root.addView(btnCity)

        val btnTestWeather = MaterialButton(context).apply {
            text = if (english) "Fetch & Speak Weather Now" else "Lấy & Nghe thử thời tiết"
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(context, 6)
            }
            setOnClickListener {
                toolsRepo.setWeatherCityKey(chosenCityKey)
                previewTv.text = if (english) "Fetching Open-Meteo..." else "Đang lấy dữ liệu thời tiết..."
                ioExecutor.execute {
                    val txt = MorningWeatherService.fetchWeatherSummary(
                        toolsRepo,
                        currentCoords?.first,
                        currentCoords?.second,
                        forceRefresh = true
                    )
                    (context as? android.app.Activity)?.runOnUiThread {
                        previewTv.text = txt ?: (if (english) "Unable to reach weather server." else "Chưa kết nối được Open-Meteo.")
                        if (!txt.isNullOrBlank()) onTestSpeakWeather()
                    }
                }
            }
        }
        root.addView(btnTestWeather)

        MaterialAlertDialogBuilder(context)
            .setTitle(if (english) "Morning Weather & Auto Speed" else "Thời tiết sáng & Tốc độ OSM")
            .setView(scroll)
            .setNegativeButton(if (english) "Cancel" else "Hủy", null)
            .setPositiveButton(if (english) "Save" else "Lưu") { _, _ ->
                toolsRepo.setWeatherGreetingEnabled(swWeather.isChecked)
                toolsRepo.setWeatherCityKey(chosenCityKey)
                toolsRepo.setSpeedAutoOsmEnabled(swAutoOsm.isChecked)
                onSaved()
            }
            .show()
    }

    private fun makeStyledInput(context: Context, hint: String, initial: String): EditText =
        EditText(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(context, 42))
            this.hint = hint
            setText(initial)
            textSize = 13f
            setSingleLine(true)
            setPadding(dp(context, 12), 0, dp(context, 12), 0)
            background = ContextCompat.getDrawable(context, R.drawable.bg_input_field)
            setTextColor(ContextCompat.getColor(context, R.color.fm_text_primary))
            setHintTextColor(ContextCompat.getColor(context, R.color.fm_text_secondary))
        }
}
