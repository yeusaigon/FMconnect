package vn.personal.vohradio.ui

import android.graphics.BitmapFactory
import android.net.Uri
import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import vn.personal.vohradio.R
import vn.personal.vohradio.data.LocalTrack
import vn.personal.vohradio.databinding.ItemTrackBinding
import vn.personal.vohradio.service.ArtworkGenerator

class TrackAdapter(
    private val onClick: (LocalTrack) -> Unit
) : ListAdapter<LocalTrack, TrackAdapter.TrackViewHolder>(DIFF_CALLBACK) {

    private var activeId: String? = null
    private var isPlayingNow: Boolean = false
    private var wallpaperTheme: String = "midnight"

    fun updateActive(trackId: String?, theme: String, playing: Boolean = false) {
        if (activeId == trackId && wallpaperTheme == theme && isPlayingNow == playing) return
        activeId = trackId
        wallpaperTheme = theme
        isPlayingNow = playing
        notifyItemRangeChanged(0, itemCount)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TrackViewHolder {
        val binding = ItemTrackBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TrackViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TrackViewHolder, position: Int) {
        val track = getItem(position)
        val isActive = track.id == activeId
        holder.bind(track, isActive, isActive && isPlayingNow, wallpaperTheme)

        holder.itemView.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN ->
                    v.animate().scaleX(0.965f).scaleY(0.965f).alpha(0.90f).setDuration(75L).start()
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(170L)
                        .setInterpolator(OvershootInterpolator(1.3f)).start()
            }
            false
        }
        holder.itemView.setOnClickListener { v ->
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            // Immediate confirmation pulse even before ExoPlayer IPC returns
            v.animate().cancel()
            v.scaleX = 0.96f
            v.scaleY = 0.96f
            v.animate().scaleX(1f).scaleY(1f).setDuration(190L)
                .setInterpolator(OvershootInterpolator(1.6f)).start()
            if (activeId != track.id) {
                activeId = track.id
                isPlayingNow = true
                notifyItemRangeChanged(0, itemCount)
            }
            onClick(track)
        }
    }

    class TrackViewHolder(private val binding: ItemTrackBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(track: LocalTrack, selected: Boolean, playing: Boolean, theme: String) {
            val ctx = binding.root.context
            binding.tvTrackTitle.text = track.title
            binding.tvTrackTitle.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (selected) R.color.fm_accent_cyan else R.color.fm_text_primary
                )
            )
            binding.tvTrackMeta.text = if (playing) "Đang phát · ${track.artist}" else track.artist
            binding.tvTrackDuration.text = when {
                playing -> "▶ ${track.durationLabel()}"
                selected -> "♪ ${track.durationLabel()}"
                else -> track.durationLabel()
            }
            binding.tvTrackDuration.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (selected) R.color.fm_accent_cyan else R.color.fm_text_secondary
                )
            )
            binding.cardTrack.strokeColor = ContextCompat.getColor(
                ctx,
                if (selected) R.color.fm_accent_cyan else R.color.fm_card_stroke
            )
            binding.cardTrack.strokeWidth = if (selected) 4 else 2
            binding.cardTrack.setCardBackgroundColor(
                ContextCompat.getColor(
                    ctx,
                    if (selected) R.color.fm_accent_soft_bg else R.color.fm_card_bg
                )
            )

            // Fast album art with generated music disc fallback
            val fallbackBytes = ArtworkGenerator.getMusicArtworkBytes(theme)
            val fallbackBmp = BitmapFactory.decodeByteArray(fallbackBytes, 0, fallbackBytes.size)
            if (!track.albumArtUri.isNullOrBlank()) {
                try {
                    binding.ivTrackArt.setImageURI(Uri.parse(track.albumArtUri))
                    if (binding.ivTrackArt.drawable == null && fallbackBmp != null) {
                        binding.ivTrackArt.setImageBitmap(fallbackBmp)
                    }
                } catch (_: Exception) {
                    if (fallbackBmp != null) binding.ivTrackArt.setImageBitmap(fallbackBmp)
                }
            } else if (fallbackBmp != null) {
                binding.ivTrackArt.setImageBitmap(fallbackBmp)
            }
        }
    }

    companion object {
        private val DIFF_CALLBACK = object : DiffUtil.ItemCallback<LocalTrack>() {
            override fun areItemsTheSame(oldItem: LocalTrack, newItem: LocalTrack): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: LocalTrack, newItem: LocalTrack): Boolean =
                oldItem == newItem
        }
    }
}
