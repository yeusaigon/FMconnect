package vn.personal.vohradio.ui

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
import vn.personal.vohradio.databinding.ItemIntlStationBinding

/**
 * Horizontal carousel adapter for 24/7 International stations.
 * Uses crisp offline vector icons & monogram squares (zero external URL logo failures).
 */
class IntlStationAdapter(
    private val onClick: (RadioStation) -> Unit
) : ListAdapter<RadioStation, IntlStationAdapter.IntlViewHolder>(DIFF_CALLBACK) {

    private var activeId: String? = null
    private var isPlaying: Boolean = false
    private var carLandscapeMode: Boolean = false
    private var carCardHeightPx: Int = 0

    fun setCarLandscapeMode(enabled: Boolean, cardHeightPx: Int = 0) {
        if (carLandscapeMode != enabled || (enabled && cardHeightPx > 0 && cardHeightPx != carCardHeightPx)) {
            carLandscapeMode = enabled
            if (cardHeightPx > 0) carCardHeightPx = cardHeightPx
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
            carCardHeightPx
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

    class IntlViewHolder(private val binding: ItemIntlStationBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(
            station: RadioStation,
            isSelected: Boolean,
            playing: Boolean,
            carLandscapeMode: Boolean,
            carCardHeightPx: Int
        ) {
            val ctx = binding.root.context
            val density = ctx.resources.displayMetrics.density
            fun dp(v: Int): Int = (v * density).toInt()

            val targetH = if (carLandscapeMode) {
                if (carCardHeightPx > 0) carCardHeightPx else dp(116)
            } else dp(118)
            (binding.cardIntl.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                val targetW = if (carLandscapeMode) ViewGroup.LayoutParams.MATCH_PARENT else dp(112)
                val mStart = if (carLandscapeMode) dp(4) else 0
                val mEnd = if (carLandscapeMode) dp(4) else dp(10)
                val mVert = if (carLandscapeMode) dp(3) else 0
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
            val spaciousCar = carLandscapeMode && targetH >= dp(112)
            val ultraCompactCar = carLandscapeMode && targetH < dp(78)
            val innerPad = when {
                spaciousCar -> dp(11)
                ultraCompactCar -> dp(6)
                carLandscapeMode -> dp(7)
                else -> dp(11)
            }
            binding.intlInnerLayout.setPadding(innerPad, innerPad, innerPad, innerPad)
            val logoSize = when {
                spaciousCar -> dp(44)
                ultraCompactCar -> dp(26)
                carLandscapeMode -> dp(34)
                else -> dp(42)
            }
            val logoLp = binding.logoContainer.layoutParams
            if (logoLp != null && logoLp.width != logoSize) {
                logoLp.width = logoSize
                logoLp.height = logoSize
                binding.logoContainer.layoutParams = logoLp
            }
            val iconSize = when {
                spaciousCar -> dp(24)
                ultraCompactCar -> dp(16)
                else -> dp(21)
            }
            val iconLp = binding.ivLogoIcon.layoutParams
            if (iconLp != null && iconLp.width != iconSize) {
                iconLp.width = iconSize
                iconLp.height = iconSize
                binding.ivLogoIcon.layoutParams = iconLp
            }
            binding.tvIntlName.textSize = when {
                spaciousCar -> 13.5f
                ultraCompactCar -> 11.5f
                carLandscapeMode -> 12f
                else -> 12.5f
            }
            binding.tvIntlGenre.visibility = if (ultraCompactCar) View.GONE else View.VISIBLE
            binding.tvIntlGenre.textSize = when {
                spaciousCar -> 11.5f
                carLandscapeMode -> 10f
                else -> 10.5f
            }
            binding.cardIntl.setCardBackgroundColor(
                ContextCompat.getColor(
                    ctx,
                    if (carLandscapeMode) R.color.fm_car_card_bg else R.color.fm_card_bg
                )
            )

            val (monogram, iconRes, shortName, genre, gradStart, gradEnd) = when (station.id) {
                "intl_bbc" -> LogoSpec("BBC", 0, "BBC World", "Tin quốc tế", "#DC2626", "#7F1D1D")
                "intl_swissjazz" -> LogoSpec("", R.drawable.ic_tab_music, "Swiss Jazz", "Jazz êm", "#D97706", "#78350F")
                "intl_groovesalad" -> LogoSpec("SFM", 0, "Groove", "Chill đêm", "#0D9488", "#115E59")
                "intl_paradise" -> LogoSpec("RP", 0, "Paradise", "Indie · Rock", "#059669", "#064E3B")
                "intl_rpmellow" -> LogoSpec("RPM", 0, "Mellow", "Acoustic", "#4F46E5", "#312E81")
                "intl_fip" -> LogoSpec("FIP", 0, "FIP France", "Pop & Soul", "#DB2777", "#701A75")
                else -> LogoSpec(station.freq.take(3), 0, station.title, station.unit, station.color, "#0F172A")
            }

            binding.logoContainer.background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor(gradStart), Color.parseColor(gradEnd))
            ).apply {
                cornerRadius = (if (spaciousCar) 12f else if (carLandscapeMode) 10f else 12f) * density
            }

            if (iconRes != 0) {
                binding.tvLogoMonogram.visibility = View.GONE
                binding.ivLogoIcon.visibility = View.VISIBLE
                binding.ivLogoIcon.setImageResource(iconRes)
            } else {
                binding.ivLogoIcon.visibility = View.GONE
                binding.tvLogoMonogram.visibility = View.VISIBLE
                binding.tvLogoMonogram.text = monogram
                binding.tvLogoMonogram.textSize = when {
                    spaciousCar && monogram.length >= 3 -> 12.5f
                    spaciousCar -> 14.5f
                    carLandscapeMode && monogram.length >= 3 -> 10.5f
                    carLandscapeMode -> 12f
                    monogram.length >= 3 -> 12.5f
                    else -> 14.5f
                }
            }

            binding.tvIntlName.text = shortName
            binding.tvIntlGenre.text = genre
            binding.cardIntl.contentDescription = "${station.title}, $genre"
            binding.cardIntl.strokeColor = ContextCompat.getColor(
                ctx,
                if (isSelected) R.color.fm_accent_cyan else R.color.fm_card_stroke
            )
            binding.cardIntl.strokeWidth = if (isSelected) 4 else 2
            binding.liveDotIntl.visibility = if (isSelected && playing) View.VISIBLE else View.GONE
        }
    }

    private data class LogoSpec(
        val monogram: String,
        val iconRes: Int,
        val shortName: String,
        val genre: String,
        val gradStart: String,
        val gradEnd: String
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
