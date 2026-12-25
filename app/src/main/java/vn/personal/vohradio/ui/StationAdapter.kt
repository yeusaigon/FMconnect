package vn.personal.vohradio.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import vn.personal.vohradio.R
import vn.personal.vohradio.data.RadioStation
import vn.personal.vohradio.databinding.ItemStationBinding
import vn.personal.vohradio.service.ArtworkGenerator

class StationAdapter(
    private val onClick: (RadioStation) -> Unit
) : ListAdapter<RadioStation, StationAdapter.StationViewHolder>(DIFF_CALLBACK) {

    private var activeId: String? = null
    private var isPlaying: Boolean = false
    private var wallpaperTheme: String = "midnight"
    private var customBg: Bitmap? = null
    private var targetCoverHeightPx: Int = 0
    private var carLandscapeMode: Boolean = false
    private var compactVectorMode: Boolean = false

    fun setCarLandscapeMode(enabled: Boolean) {
        if (carLandscapeMode != enabled) {
            carLandscapeMode = enabled
            notifyItemRangeChanged(0, itemCount)
        }
    }

    fun setCompactVectorMode(enabled: Boolean) {
        if (compactVectorMode != enabled) {
            compactVectorMode = enabled
            notifyItemRangeChanged(0, itemCount)
        }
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
        wallpaperTheme = theme
        customBg = bitmap
        notifyItemRangeChanged(0, itemCount)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StationViewHolder {
        val binding = ItemStationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return StationViewHolder(binding)
    }

    override fun onBindViewHolder(holder: StationViewHolder, position: Int) {
        val station = getItem(position)
        holder.bind(
            station,
            station.id == activeId,
            station.id == activeId && isPlaying,
            wallpaperTheme,
            customBg,
            targetCoverHeightPx,
            carLandscapeMode,
            compactVectorMode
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
            wallpaperTheme: String,
            customBg: Bitmap?,
            coverHeightPx: Int,
            carLandscapeMode: Boolean,
            compactVectorMode: Boolean
        ) {
            val density = binding.root.resources.displayMetrics.density
            if (coverHeightPx > 0) {
                val frame = binding.stationInnerFrame
                val lp = frame.layoutParams
                if (lp != null && lp.height != coverHeightPx) {
                    lp.height = coverHeightPx
                    frame.layoutParams = lp
                }
            }

            // Use sharp auto-sizing vector tiles on Car Cockpit OR compact wide/short grids
            // so square 1:1 artwork bitmaps never get centerCrop-sliced at top/bottom!
            val useVectorTile = carLandscapeMode || compactVectorMode ||
                (coverHeightPx in 1 until (84f * density).toInt())
            if (useVectorTile) {
                binding.ivCover.visibility = View.GONE
                binding.carTileOverlay.visibility = View.VISIBLE
                val accent = try {
                    Color.parseColor(station.color)
                } catch (_: Exception) {
                    Color.parseColor("#1B8DC4")
                }
                val startColor = blendColors(accent, Color.parseColor("#0B111E"), 0.58f)
                val endColor = blendColors(accent, Color.parseColor("#070A12"), 0.16f)
                binding.carTileOverlay.background = GradientDrawable(
                    GradientDrawable.Orientation.TL_BR,
                    intArrayOf(startColor, endColor)
                ).apply {
                    cornerRadius = 12f * density
                }
                binding.carAccentStripe.background = GradientDrawable().apply {
                    setColor(blendColors(accent, Color.WHITE, 0.28f))
                    cornerRadius = 2f * density
                }
                binding.tvCarBadge.text = when (station.id) {
                    "am610khz" -> "AM"
                    "vovgthcm" -> "GT"
                    else -> "FM"
                }
                binding.tvCarFreq.text = station.freq
                binding.tvCarUnit.text = station.unit
                binding.cardStation.contentDescription = station.title
                updateBadgeGeometry(density, compact = true)
            } else {
                binding.carTileOverlay.visibility = View.GONE
                binding.ivCover.visibility = View.VISIBLE
                val bytes = ArtworkGenerator.getStationArtworkBytes(station, wallpaperTheme, customBg)
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bmp != null) binding.ivCover.setImageBitmap(bmp)
                binding.ivCover.contentDescription = station.title
                updateBadgeGeometry(density, compact = false)
            }

            val catIconRes = when {
                station.id == "vovgthcm" -> R.drawable.ic_car
                station.id == "fm956mhz" -> R.drawable.ic_cat_clock
                station.category == "music" -> R.drawable.ic_tab_music
                station.category == "traffic" -> R.drawable.ic_car
                else -> R.drawable.ic_cat_news
            }
            binding.ivCatIcon.setImageResource(catIconRes)
            binding.catIconBadge.visibility = if (station.id.startsWith("intl_")) View.GONE else View.VISIBLE

            binding.cardStation.strokeColor = if (isSelected) {
                ContextCompat.getColor(binding.root.context, R.color.fm_accent_cyan)
            } else {
                ContextCompat.getColor(binding.root.context, R.color.fm_card_stroke)
            }
            binding.cardStation.strokeWidth = if (isSelected) 4 else 2
            binding.liveDotIndicator.visibility = if (isSelected && playing) View.VISIBLE else View.GONE
        }

        private fun updateBadgeGeometry(density: Float, compact: Boolean) {
            val badgeSize = ((if (compact) 19 else 22) * density).toInt()
            val badgeMargin = ((if (compact) 6 else 8) * density).toInt()
            val iconSize = ((if (compact) 11 else 13) * density).toInt()
            val dotTop = ((if (compact) 11 else 14) * density).toInt()
            val dotEnd = ((if (compact) 29 else 35) * density).toInt()

            (binding.catIconBadge.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
                if (lp.width != badgeSize || lp.topMargin != badgeMargin) {
                    lp.width = badgeSize
                    lp.height = badgeSize
                    lp.topMargin = badgeMargin
                    lp.marginEnd = badgeMargin
                    binding.catIconBadge.layoutParams = lp
                }
            }
            (binding.ivCatIcon.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
                if (lp.width != iconSize) {
                    lp.width = iconSize
                    lp.height = iconSize
                    binding.ivCatIcon.layoutParams = lp
                }
            }
            (binding.liveDotIndicator.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
                if (lp.topMargin != dotTop || lp.marginEnd != dotEnd) {
                    lp.topMargin = dotTop
                    lp.marginEnd = dotEnd
                    binding.liveDotIndicator.layoutParams = lp
                }
            }
        }
    }

    companion object {
        private fun blendColors(c1: Int, c2: Int, ratioC1: Float): Int {
            val r1 = ratioC1.coerceIn(0f, 1f)
            val r2 = 1f - r1
            return Color.rgb(
                (Color.red(c1) * r1 + Color.red(c2) * r2).toInt(),
                (Color.green(c1) * r1 + Color.green(c2) * r2).toInt(),
                (Color.blue(c1) * r1 + Color.blue(c2) * r2).toInt()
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
