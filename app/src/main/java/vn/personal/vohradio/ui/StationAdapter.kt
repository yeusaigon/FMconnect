package vn.personal.vohradio.ui

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import vn.personal.vohradio.R
import vn.personal.vohradio.data.RadioStation
import vn.personal.vohradio.data.StationLayoutPolicy
import vn.personal.vohradio.data.VnTileStyle
import vn.personal.vohradio.databinding.ItemStationBinding

/**
 * Unified, zero-overlap Vietnam radio station card styled cleanly alongside
 * the International 24/7 cards. Automatically switches between Vertical Card
 * (Portrait / Foldable / Spacious Car) and Horizontal Compact Card
 * (Phone Landscape S23 Ultra / Split-Screen Car) via StationLayoutPolicy.
 */
class StationAdapter(
    private val onClick: (RadioStation) -> Unit
) : ListAdapter<RadioStation, StationAdapter.StationViewHolder>(DIFF_CALLBACK) {

    private var activeId: String? = null
    private var isPlaying: Boolean = false
    private var targetCoverHeightPx: Int = 0
    private var carLandscapeMode: Boolean = false

    fun setCarLandscapeMode(enabled: Boolean) {
        if (carLandscapeMode != enabled) {
            carLandscapeMode = enabled
            notifyItemRangeChanged(0, itemCount)
        }
    }

    /** Retained for backward-compatibility with callers; layout now adapts purely from cover height. */
    fun setCompactVectorMode(enabled: Boolean) {
        // No-op: every screen size now renders crisp zero-overlap vector cards via StationLayoutPolicy.
    }

    fun setCoverHeightPx(px: Int) {
        if (px > 0 && px != targetCoverHeightPx) {
            targetCoverHeightPx = px
            notifyItemRangeChanged(0, itemCount)
        }
    }

    fun updatePlaybackState(stationId: String?, playing: Boolean) {
        if (activeId == stationId && isPlaying == playing) return
        activeId = stationId
        isPlaying = playing
        notifyItemRangeChanged(0, itemCount)
    }

    fun updateWallpaper(theme: String, bitmap: Bitmap?) {
        // Cards adapt cleanly to Dark / Light / Car surface tokens while keeping station badge gradients crisp.
        notifyItemRangeChanged(0, itemCount)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StationViewHolder {
        val binding = ItemStationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return StationViewHolder(binding)
    }

    override fun onBindViewHolder(holder: StationViewHolder, position: Int) {
        val station = getItem(position)
        holder.bind(
            station = station,
            isSelected = station.id == activeId,
            playing = station.id == activeId && isPlaying,
            coverHeightPx = targetCoverHeightPx,
            carLandscapeMode = carLandscapeMode
        )

        holder.itemView.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.95f).scaleY(0.95f).setDuration(80L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(170L)
                        .setInterpolator(OvershootInterpolator(1.25f)).start()
            }
            false
        }
        holder.itemView.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onClick(station)
        }
    }

    class StationViewHolder(private val binding: ItemStationBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(
            station: RadioStation,
            isSelected: Boolean,
            playing: Boolean,
            coverHeightPx: Int,
            carLandscapeMode: Boolean
        ) {
            val ctx = binding.root.context
            val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
            fun dp(v: Int): Int = (v * density).toInt()

            val effectiveHeightPx = if (coverHeightPx > 0) coverHeightPx else dp(98)
            val heightDp = (effectiveHeightPx / density).toInt()

            val frame = binding.stationInnerFrame
            val lp = frame.layoutParams
            if (lp != null && lp.height != effectiveHeightPx) {
                lp.height = effectiveHeightPx
                frame.layoutParams = lp
            }

            val spec = resolveStationVisualSpec(station)
            val metrics = StationLayoutPolicy.computeVnTileMetrics(heightDp, carLandscapeMode)
            val badgeBg = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor(spec.gradStart), Color.parseColor(spec.gradEnd))
            ).apply {
                cornerRadius = (if (metrics.logoDp <= 28) 8.5f else 10f) * density
            }

            if (metrics.style == VnTileStyle.VERTICAL_CARD) {
                binding.vnCardVertical.visibility = View.VISIBLE
                binding.vnCardHorizontal.visibility = View.GONE
                binding.vnCardVertical.setPadding(
                    dp(metrics.paddingHdp),
                    dp(metrics.paddingVdp),
                    dp(metrics.paddingHdp),
                    dp(metrics.paddingVdp)
                )

                val logoPx = dp(metrics.logoDp)
                binding.vnLogoBoxV.layoutParams = binding.vnLogoBoxV.layoutParams.apply {
                    width = logoPx
                    height = logoPx
                }
                binding.vnLogoBoxV.background = badgeBg
                if (spec.monogram.isNotEmpty()) {
                    binding.tvVnLogoMonogramV.visibility = View.VISIBLE
                    binding.ivVnLogoIconV.visibility = View.GONE
                    binding.tvVnLogoMonogramV.text = spec.monogram
                } else {
                    binding.tvVnLogoMonogramV.visibility = View.GONE
                    binding.ivVnLogoIconV.visibility = View.VISIBLE
                    val iconPx = dp(metrics.iconDp)
                    binding.ivVnLogoIconV.layoutParams = binding.ivVnLogoIconV.layoutParams.apply {
                        width = iconPx
                        height = iconPx
                    }
                    binding.ivVnLogoIconV.setImageResource(spec.iconRes)
                }

                binding.tvVnBandPillV.text = spec.bandLabel
                binding.tvVnBandPillV.visibility = if (metrics.showBandPill) View.VISIBLE else View.GONE
                binding.tvVnFreqV.text = station.freq
                binding.tvVnFreqV.textSize = metrics.freqSp
                binding.tvVnUnitV.text = station.unit
                binding.tvVnGenreV.text = spec.shortGenre
                binding.tvVnGenreV.visibility = if (metrics.showSubtitle) View.VISIBLE else View.GONE
                binding.liveDotV.visibility = if (isSelected && playing) View.VISIBLE else View.GONE
                updatePulseDot(binding.liveDotV, isSelected && playing)
            } else {
                binding.vnCardVertical.visibility = View.GONE
                binding.vnCardHorizontal.visibility = View.VISIBLE
                binding.vnCardHorizontal.setPadding(
                    dp(metrics.paddingHdp),
                    dp(metrics.paddingVdp),
                    dp(metrics.paddingHdp),
                    dp(metrics.paddingVdp)
                )

                val logoPx = dp(metrics.logoDp)
                binding.vnLogoBoxH.layoutParams = binding.vnLogoBoxH.layoutParams.apply {
                    width = logoPx
                    height = logoPx
                }
                binding.vnLogoBoxH.background = badgeBg
                if (spec.monogram.isNotEmpty()) {
                    binding.tvVnLogoMonogramH.visibility = View.VISIBLE
                    binding.ivVnLogoIconH.visibility = View.GONE
                    binding.tvVnLogoMonogramH.text = spec.monogram
                    binding.tvVnLogoMonogramH.textSize = if (metrics.logoDp <= 28) 10f else 11f
                } else {
                    binding.tvVnLogoMonogramH.visibility = View.GONE
                    binding.ivVnLogoIconH.visibility = View.VISIBLE
                    val iconPx = dp(metrics.iconDp)
                    binding.ivVnLogoIconH.layoutParams = binding.ivVnLogoIconH.layoutParams.apply {
                        width = iconPx
                        height = iconPx
                    }
                    binding.ivVnLogoIconH.setImageResource(spec.iconRes)
                }

                binding.tvVnFreqH.text = station.freq
                binding.tvVnSubH.text = "${station.unit} · ${spec.shortGenre}"
                binding.liveDotH.visibility = if (isSelected && playing) View.VISIBLE else View.GONE
                updatePulseDot(binding.liveDotH, isSelected && playing)
            }

            binding.cardStation.setCardBackgroundColor(
                ContextCompat.getColor(
                    ctx,
                    if (carLandscapeMode) R.color.fm_car_card_bg else R.color.fm_card_bg
                )
            )
            binding.cardStation.strokeColor = ContextCompat.getColor(
                ctx,
                if (isSelected) R.color.fm_accent_cyan else R.color.fm_card_stroke
            )
            binding.cardStation.strokeWidth = if (isSelected) 4 else 2
            binding.cardStation.cardElevation = if (isSelected) dp(3).toFloat() else 0f
            binding.cardStation.contentDescription = "${station.title}, ${spec.shortGenre}"
        }

        private fun updatePulseDot(dot: View, active: Boolean) {
            if (active) {
                if (dot.animation == null) {
                    val pulse = android.view.animation.AlphaAnimation(1.0f, 0.35f).apply {
                        duration = 850L
                        repeatMode = android.view.animation.Animation.REVERSE
                        repeatCount = android.view.animation.Animation.INFINITE
                    }
                    dot.startAnimation(pulse)
                }
            } else {
                dot.clearAnimation()
            }
        }
    }

    private data class VnVisualSpec(
        val monogram: String,
        val iconRes: Int,
        val bandLabel: String,
        val shortGenre: String,
        val gradStart: String,
        val gradEnd: String
    )

    companion object {
        private fun resolveStationVisualSpec(station: RadioStation): VnVisualSpec = when (station.id) {
            "am610khz" -> VnVisualSpec("VOH", 0, "AM", "Thời sự", "#2563EB", "#1E3A8A")
            "fm877mhz" -> VnVisualSpec("", R.drawable.ic_cat_news, "FM", "Nhịp sống", "#059669", "#064E3B")
            "vovgthcm" -> VnVisualSpec("", R.drawable.ic_car, "GT", "Giao thông", "#E11D48", "#881337")
            "fm925mhz" -> VnVisualSpec("", R.drawable.ic_tab_music, "FM", "Âm nhạc", "#7C3AED", "#4C1D95")
            "fm956mhz" -> VnVisualSpec("", R.drawable.ic_cat_clock, "FM", "Đời sống", "#D97706", "#78350F")
            "fm999mhz" -> VnVisualSpec("", R.drawable.ic_tab_radio, "FM", "Tổng hợp", "#0284C7", "#0C4A6E")
            else -> VnVisualSpec(
                monogram = "",
                iconRes = R.drawable.ic_tab_radio,
                bandLabel = station.unit.take(3).uppercase(),
                shortGenre = station.subtitle.substringBefore("·").trim().ifBlank { station.unit },
                gradStart = station.color,
                gradEnd = "#0F172A"
            )
        }

        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<RadioStation>() {
            override fun areItemsTheSame(oldItem: RadioStation, newItem: RadioStation): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: RadioStation, newItem: RadioStation): Boolean =
                oldItem == newItem
        }
    }
}
