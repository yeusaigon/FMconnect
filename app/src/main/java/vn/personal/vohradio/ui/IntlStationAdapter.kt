package vn.personal.vohradio.ui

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
import vn.personal.vohradio.databinding.ItemIntlStationBinding

/**
 * International 24/7 radio adapter featuring bespoke iOS Vibrant Squircle 1A glyphs
 * (globe BBC, Swiss saxophone, moon/leaf ambient, mountain paradise, acoustic guitar, Eiffel Tower)
 * and strictly ONE crisp text label beneath each icon (zero description/subtitle).
 */
class IntlStationAdapter(
    private val onClick: (RadioStation) -> Unit
) : ListAdapter<RadioStation, IntlStationAdapter.IntlViewHolder>(DIFF_CALLBACK) {

    private var activeId: String? = null
    private var isPlaying: Boolean = false
    private var carLandscapeMode: Boolean = false
    private var carCardHeightPx: Int = 0
    private var phoneLandscapeMode: Boolean = false
    private var gridMode: Boolean = false

    fun setGridMode(enabled: Boolean) {
        if (gridMode != enabled) {
            gridMode = enabled
            notifyItemRangeChanged(0, itemCount)
        }
    }

    fun setCarLandscapeMode(enabled: Boolean, cardHeightPx: Int = 0) {
        if (carLandscapeMode != enabled || (enabled && cardHeightPx > 0 && cardHeightPx != carCardHeightPx)) {
            carLandscapeMode = enabled
            if (enabled) phoneLandscapeMode = false
            if (cardHeightPx > 0) carCardHeightPx = cardHeightPx
            notifyItemRangeChanged(0, itemCount)
        }
    }

    fun setPhoneLandscapeMode(enabled: Boolean) {
        if (phoneLandscapeMode != enabled) {
            phoneLandscapeMode = enabled
            notifyItemRangeChanged(0, itemCount)
        }
    }

    fun updatePlaybackState(stationId: String?, playing: Boolean) {
        if (activeId == stationId && isPlaying == playing) return
        activeId = stationId
        isPlaying = playing
        notifyItemRangeChanged(0, itemCount)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): IntlViewHolder {
        val binding = ItemIntlStationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return IntlViewHolder(binding)
    }

    override fun onBindViewHolder(holder: IntlViewHolder, position: Int) {
        val station = getItem(position)
        holder.bind(
            station,
            station.id == activeId,
            station.id == activeId && isPlaying,
            carLandscapeMode,
            carCardHeightPx,
            phoneLandscapeMode,
            gridMode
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

    class IntlViewHolder(private val binding: ItemIntlStationBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(
            station: RadioStation,
            isSelected: Boolean,
            playing: Boolean,
            carLandscapeMode: Boolean,
            carCardHeightPx: Int,
            phoneLandscapeMode: Boolean,
            gridMode: Boolean
        ) {
            val ctx = binding.root.context
            val density = ctx.resources.displayMetrics.density.coerceAtLeast(1f)
            fun dp(v: Int): Int = (v * density).toInt()

            val carHeightDp = if (carCardHeightPx > 0) (carCardHeightPx / density).toInt() else 106
            val metrics = StationLayoutPolicy.computeIntlTileMetrics(
                carLandscape = carLandscapeMode,
                carCardHeightDp = carHeightDp,
                phoneLandscape = phoneLandscapeMode
            )
            val targetH = if (carLandscapeMode && carCardHeightPx > 0) carCardHeightPx else dp(metrics.heightDp)
            (binding.cardIntl.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                val targetW = if (metrics.widthDp == 0 || gridMode) ViewGroup.LayoutParams.MATCH_PARENT else dp(metrics.widthDp)
                val mStart = if (carLandscapeMode) dp(2) else 0
                val mEnd = if (carLandscapeMode) dp(2) else if (gridMode) 0 else dp(if (phoneLandscapeMode) 8 else 10)
                val mVert = if (carLandscapeMode) dp(2) else if (gridMode) dp(4) else 0
                if (lp.width != targetW || lp.height != targetH || lp.marginEnd != mEnd || lp.topMargin != mVert) {
                    lp.width = targetW
                    lp.height = targetH
                    lp.marginStart = mStart
                    lp.marginEnd = mEnd
                    lp.topMargin = mVert
                    lp.bottomMargin = mVert
                    binding.cardIntl.layoutParams = lp
                }
            }

            val innerPad = dp(metrics.paddingDp)
            binding.intlInnerLayout.setPadding(innerPad, innerPad, innerPad, innerPad)

            val sqSize = dp(metrics.logoDp)
            val sqLp = binding.intlSquircleCard.layoutParams
            if (sqLp != null && (sqLp.width != sqSize || sqLp.height != sqSize)) {
                sqLp.width = sqSize
                sqLp.height = sqSize
                binding.intlSquircleCard.layoutParams = sqLp
            }
            binding.intlSquircleCard.radius = metrics.logoDp * 0.23f * density

            val accentColor = ContextCompat.getColor(ctx, R.color.fm_accent_cyan)
            val primaryColor = ContextCompat.getColor(ctx, R.color.fm_text_primary)
            binding.intlSquircleCard.strokeColor = if (isSelected) accentColor else Color.TRANSPARENT
            binding.intlSquircleCard.strokeWidth = if (isSelected) dp(2) else 0
            binding.intlSquircleCard.cardElevation = if (isSelected) dp(5).toFloat() else dp(2).toFloat()

            val (artRes, shortName, showBbcTiles) = when (station.id) {
                "intl_bbc" -> IntlGlyphSpec(R.drawable.ic_intl_sq_bbc, "BBC World", true)
                "intl_swissjazz" -> IntlGlyphSpec(R.drawable.ic_intl_sq_swissjazz, "Swiss Jazz", false)
                "intl_groovesalad" -> IntlGlyphSpec(R.drawable.ic_intl_sq_groovesalad, "Groove Salad", false)
                "intl_paradise" -> IntlGlyphSpec(R.drawable.ic_intl_sq_paradise, "Paradise", false)
                "intl_rpmellow" -> IntlGlyphSpec(R.drawable.ic_intl_sq_rpmellow, "Mellow", false)
                "intl_fip" -> IntlGlyphSpec(R.drawable.ic_intl_sq_fip, "FIP France", false)
                else -> IntlGlyphSpec(R.drawable.ic_intl_sq_bbc, station.title, false)
            }

            binding.ivIntlArt.setImageResource(artRes)
            if (showBbcTiles) {
                binding.bbcTilesOverlay.visibility = View.VISIBLE
                val tileH = (metrics.logoDp * 0.22f).toInt().coerceIn(10, 18)
                val fontSp = (metrics.logoDp * 0.145f).coerceIn(7f, 11.5f)
                val bottomMargin = (metrics.logoDp * 0.17f).toInt().coerceIn(6, 15)
                val padH = (metrics.logoDp * 0.12f).toInt().coerceIn(4, 10)
                (binding.bbcTilesOverlay.layoutParams as? ViewGroup.MarginLayoutParams)?.let { olp ->
                    olp.bottomMargin = dp(bottomMargin)
                    binding.bbcTilesOverlay.layoutParams = olp
                }
                binding.bbcTilesOverlay.setPadding(dp(padH), 0, dp(padH), 0)
                listOf(binding.tvBbc1, binding.tvBbc2, binding.tvBbc3).forEach { tv ->
                    tv.layoutParams = tv.layoutParams.apply { height = dp(tileH) }
                    tv.textSize = fontSp
                }
            } else {
                binding.bbcTilesOverlay.visibility = View.GONE
            }

            binding.tvIntlName.text = shortName
            binding.tvIntlName.textSize = metrics.titleSp
            binding.tvIntlName.setTextColor(if (isSelected) accentColor else primaryColor)
            binding.cardIntl.contentDescription = station.title

            binding.cardIntl.setCardBackgroundColor(Color.TRANSPARENT)
            binding.cardIntl.strokeWidth = 0
            binding.cardIntl.cardElevation = 0f

            binding.liveDotIntl.visibility = if (isSelected && playing) View.VISIBLE else View.GONE
            updatePulseDot(binding.liveDotIntl, isSelected && playing)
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

    private data class IntlGlyphSpec(
        val artRes: Int,
        val shortName: String,
        val showBbcTiles: Boolean
    )

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<RadioStation>() {
            override fun areItemsTheSame(oldItem: RadioStation, newItem: RadioStation): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: RadioStation, newItem: RadioStation): Boolean =
                oldItem == newItem
        }
    }
}
