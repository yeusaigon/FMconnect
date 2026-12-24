package vn.personal.vohradio.ui

import android.view.HapticFeedbackConstants
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import vn.personal.vohradio.data.RadioStation
import vn.personal.vohradio.databinding.ItemOrderStationBinding

class OrderAdapter(
    private val items: MutableList<RadioStation>,
    private val onOrderChanged: (List<RadioStation>) -> Unit
) : RecyclerView.Adapter<OrderAdapter.OrderViewHolder>() {

    fun replaceItems(newItems: List<RadioStation>) {
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder {
        val binding = ItemOrderStationBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return OrderViewHolder(binding)
    }

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) {
        holder.bind(items[position], position, items.size)
        holder.binding.btnMoveUp.setOnClickListener { v ->
            if (position > 0) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                val moved = items.removeAt(position)
                items.add(position - 1, moved)
                notifyDataSetChanged()
                onOrderChanged(items.toList())
            }
        }
        holder.binding.btnMoveDown.setOnClickListener { v ->
            if (position < items.size - 1) {
                v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                val moved = items.removeAt(position)
                items.add(position + 1, moved)
                notifyDataSetChanged()
                onOrderChanged(items.toList())
            }
        }
    }

    override fun getItemCount(): Int = items.size

    class OrderViewHolder(val binding: ItemOrderStationBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(station: RadioStation, pos: Int, total: Int) {
            binding.tvOrderNum.text = "#${pos + 1}"
            binding.tvOrderTitle.text = station.title
            binding.tvOrderSub.text = "${station.freq} ${station.unit}"
            binding.btnMoveUp.isEnabled = pos > 0
            binding.btnMoveDown.isEnabled = pos < total - 1
        }
    }
}
