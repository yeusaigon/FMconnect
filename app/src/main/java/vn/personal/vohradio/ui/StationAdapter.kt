package vn.personal.vohradio.ui

import android.graphics.Bitmap
import android.graphics.Color
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.AlphaAnimation
import android.view.animation.Animation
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
 * Vietnam Radio adapter featuring iOS Vibrant Squircle 1B (Hero-Type + bespoke motif per station)
 * and strictly ONE crisp text label beneath/beside each icon (zero description/subtitle).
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

    fun setCompactVectorMode(enabled: Boolean) {
        // Unified bespoke iOS squircle tiles adapt purely from cover height.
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
                MotionEvent.ACTION_DOWN -> v.animate().scaleX(0.92f).scaleY(0.92f).setDuration(75L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).setDuration(190L)
                        .setInterpolator(OvershootInterpolator(1.35f)).start()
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

            val effectiveHeightPx = if (coverHeightPx > 0) coverHeightPx else dp(102)
            val heightDp = (effectiveHeightPx / density).toInt()

            val frame = binding.stationInnerFrame
            val lp = frame.layoutParams
            if (lp != null && lp.height != effectiveHeightPx) {
                lp.height = effectiveHeightPx
                frame.layoutParams = lp
            }

            val spec = resolveHeroSpec(station)
            val metrics = StationLayoutPolicy.computeVnTileMetrics(heightDp, carLandscapeMode)
            val accentColor = ContextCompat.getColor(ctx, R.color.fm_accent_cyan)
            val primaryColor = ContextCompat.getColor(ctx, R.color.fm_text_primary)
            val singleLabel = "${station.freq} ${station.unit}".trim()

            if (metrics.style == VnTileStyle.VERTICAL_CARD) {
                binding.vnCardVertical.visibility = View.VISIBLE
                binding.vnCardHorizontal.visibility = View.GONE
                binding.vnCardVertical.setPadding(
                    dp(metrics.paddingHdp),
                    dp(metrics.paddingVdp),
                    dp(metrics.paddingHdp),
                    dp(metrics.paddingVdp)
                )

                val sqPx = dp(metrics.logoDp)
                binding.vnSquircleCardV.layoutParams = binding.vnSquircleCardV.layoutParams.apply {
                    width = sqPx
                    height = sqPx
                }
                binding.vnSquircleCardV.radius = metrics.logoDp * 0.23f * density
                binding.vnSquircleCardV.strokeColor = if (isSelected) accentColor else Color.TRANSPARENT
                binding.vnSquircleCardV.strokeWidth = if (isSelected) dp(2) else 0
                binding.vnSquircleCardV.cardElevation = if (isSelected) dp(5).toFloat() else dp(2).toFloat()

                binding.ivVnBgV.setImageResource(spec.bgRes)
                binding.tvVnTopTagV.text = spec.topTag
                binding.tvVnTopTagV.setTextColor(Color.parseColor(spec.tagColorHex))
                binding.tvVnTopTagV.textSize = if (metrics.logoDp >= 68) 7.5f else 6.5f
                binding.tvVnHeroNumV.text = station.freq
                binding.tvVnInnerSubV.text = spec.innerSub
                binding.tvVnInnerSubV.visibility = if (spec.innerSub.isNotEmpty()) View.VISIBLE else View.GONE

                binding.tvVnFreqV.text = singleLabel
                binding.tvVnFreqV.textSize = metrics.freqSp
                binding.tvVnFreqV.setTextColor(if (isSelected) accentColor else primaryColor)

                binding.liveDotV.visibility = if (isSelected && playing) View.VISIBLE else View.GONE
                updatePulseDot(binding.liveDotV, isSelected && playing)

                // Pure borderless floating iOS squircle grid!
                binding.cardStation.setCardBackgroundColor(Color.TRANSPARENT)
                binding.cardStation.strokeWidth = 0
                binding.cardStation.cardElevation = 0f
            } else {
                binding.vnCardVertical.visibility = View.GONE
                binding.vnCardHorizontal.visibility = View.VISIBLE
                binding.vnCardHorizontal.setPadding(
                    dp(metrics.paddingHdp),
                    dp(metrics.paddingVdp),
                    dp(metrics.paddingHdp),
                    dp(metrics.paddingVdp)
                )

                val sqPx = dp(metrics.logoDp)
                binding.vnSquircleCardH.layoutParams = binding.vnSquircleCardH.layoutParams.apply {
                    width = sqPx
                    height = sqPx
                }
                binding.vnSquircleCardH.radius = metrics.logoDp * 0.23f * density
                binding.ivVnBgH.setImageResource(spec.bgRes)
                binding.tvVnHeroNumH.text = station.freq

                binding.tvVnFreqH.text = singleLabel
                binding.tvVnFreqH.textSize = metrics.freqSp
                binding.tvVnFreqH.setTextColor(if (isSelected) accentColor else primaryColor)

                binding.liveDotH.visibility = if (isSelected && playing) View.VISIBLE else View.GONE
                updatePulseDot(binding.liveDotH, isSelected && playing)

                binding.cardStation.setCardBackgroundColor(
                    ContextCompat.getColor(
                        ctx,
                        if (carLandscapeMode) R.color.fm_car_card_bg else R.color.fm_card_bg
                    )
                )
                binding.cardStation.strokeColor = if (isSelected) accentColor else ContextCompat.getColor(ctx, R.color.fm_card_stroke)
                binding.cardStation.strokeWidth = if (isSelected) dp(2) else 1
                binding.cardStation.cardElevation = if (isSelected) dp(3).toFloat() else 0f
            }
            binding.cardStation.contentDescription = station.title
        }

        private fun updatePulseDot(dot: View, active: Boolean) {
            if (active) {
                if (dot.animation == null) {
                    val pulse = AlphaAnimation(1.0f, 0.35f).apply {
                        duration = 850L
                        repeatMode = Animation.REVERSE
                        repeatCount = Animation.INFINITE
                    }
                    dot.startAnimation(pulse)
                }
            } else {
                dot.clearAnimation()
            }
        }
    }

    private data class VnHeroSpec(
        val bgRes: Int,
        val topTag: String,
        val innerSub: String,
        val tagColorHex: String
    )

    companion object {
        private fun resolveHeroSpec(station: RadioStation): VnHeroSpec = when (station.id) {
            "am610khz" -> VnHeroSpec(R.drawable.bg_vn_sq_am610, "VOH · AM", "", "#BFDBFE")
            "fm877mhz" -> VnHeroSpec(R.drawable.bg_vn_sq_fm877, "FM · LIVE", "", "#A7F3D0")
            "vovgthcm" -> VnHeroSpec(R.drawable.bg_vn_sq_vovgt910, "VOV GT", "HCM", "#FFFFFF")
            "fm925mhz" -> VnHeroSpec(R.drawable.bg_vn_sq_fm925, "♫ MUSIC", "MHz", "#E9D5FF")
            "fm956mhz" -> VnHeroSpec(R.drawable.bg_vn_sq_fm956, "FM · LIFE", "MHz", "#FEF3C7")
            "fm999mhz" -> VnHeroSpec(R.drawable.bg_vn_sq_fm999, "VOH · FM", "MHz", "#BAE6FD")
            else -> VnHeroSpec(R.drawable.bg_vn_sq_fm999, station.unit.uppercase(), "", "#E0F2FE")
        }

        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<RadioStation>() {
            override fun areItemsTheSame(oldItem: RadioStation, newItem: RadioStation): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: RadioStation, newItem: RadioStation): Boolean =
                oldItem == newItem
        }
    }
}
