package com.example.bankapp.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.bankapp.R
import com.example.bankapp.model.Account
import com.example.bankapp.model.Card
import com.google.android.material.radiobutton.MaterialRadioButton
import java.text.NumberFormat
import java.util.Locale

data class TargetAccountItem(
    val account: Account,
    val card: Card?
)

class TargetAccountAdapter(
    private val items: List<TargetAccountItem>,
    private val onSelected: (TargetAccountItem) -> Unit
) : RecyclerView.Adapter<TargetAccountAdapter.ViewHolder>() {

    private var selectedPosition = RecyclerView.NO_POSITION

    private val moneyFormatter: NumberFormat =
        NumberFormat.getNumberInstance(Locale("uk", "UA")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }

    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val radio: MaterialRadioButton = itemView.findViewById(R.id.radioSelected)
        val textTitle: TextView = itemView.findViewById(R.id.textCardTitle)
        val textSubtitle: TextView = itemView.findViewById(R.id.textCardSubtitle)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_target_card, parent, false)
        return ViewHolder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = items[position]
        val acc = item.account
        val ctx = holder.itemView.context

        // Маскуємо номер картки, якщо є; інакше — останні цифри рахунку
        val masked = item.card?.cardNumber?.let { maskCardNumber(it) }
            ?: "Рахунок ••${acc.accountNumber.takeLast(4)}"
        holder.textTitle.text = masked

        val typeLabel = when (acc.type.uppercase(Locale.ROOT)) {
            "DEBIT" -> ctx.getString(R.string.card_type_debit)
            "CREDIT" -> ctx.getString(R.string.card_type_credit)
            "DEPOSIT" -> ctx.getString(R.string.card_type_deposit)
            else -> acc.type
        }

        val own = acc.ownFunds()
        holder.textSubtitle.text = "$typeLabel • Власні: ${moneyFormatter.format(own)} ₴"

        holder.radio.isChecked = position == selectedPosition

        val clickListener = View.OnClickListener {
            val oldPos = selectedPosition
            selectedPosition = holder.adapterPosition
            if (oldPos != RecyclerView.NO_POSITION) {
                notifyItemChanged(oldPos)
            }
            notifyItemChanged(selectedPosition)
            onSelected(item)
        }

        holder.itemView.setOnClickListener(clickListener)
        holder.radio.setOnClickListener(clickListener)
    }

    private fun maskCardNumber(number: String): String {
        val digits = number.filter { it.isDigit() }
        return if (digits.length >= 4) {
            "•••• ${digits.takeLast(4)}"
        } else {
            "•••• $number"
        }
    }
}
