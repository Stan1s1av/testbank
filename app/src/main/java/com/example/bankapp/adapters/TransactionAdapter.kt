package com.example.bankapp.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.example.bankapp.R
import com.example.bankapp.model.Transaction
import java.text.NumberFormat
import java.util.Locale

class TransactionAdapter(
    private val onItemClick: (Transaction) -> Unit,
    private var currentAccountId: Int? = null
) : RecyclerView.Adapter<TransactionAdapter.TxViewHolder>() {

    private val items = mutableListOf<Transaction>()

    private val nf: NumberFormat = NumberFormat.getNumberInstance(Locale("uk", "UA")).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }

    /** Оновити список для конкретного рахунку */
    fun updateForAccount(accountId: Int, newItems: List<Transaction>) {
        currentAccountId = accountId
        items.clear()
        items.addAll(newItems)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TxViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_transaction, parent, false)
        return TxViewHolder(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: TxViewHolder, position: Int) {
        val tx = items[position]
        holder.bind(tx, currentAccountId, nf)

        holder.itemView.setOnClickListener {
            onItemClick(tx)
        }
    }

    class TxViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val textTitle: TextView = view.findViewById(R.id.textTxTitle)
        private val textDate: TextView = view.findViewById(R.id.textTxDate)
        private val textAmount: TextView = view.findViewById(R.id.textTxAmount)

        fun bind(tx: Transaction, currentAccountId: Int?, nf: NumberFormat) {
            val ctx = itemView.context
            val isOutgoing = currentAccountId != null && tx.fromAccountId == currentAccountId
            val isIncoming = currentAccountId != null && tx.toAccountId == currentAccountId

            // Заголовок
            textTitle.text = when {
                isOutgoing -> "Переказ з вашої картки"
                isIncoming -> "Надходження на вашу картку"
                else -> "Операція"
            }

            // Дата/час
            textDate.text = tx.createdAt

            // Знак і колір суми
            val sign = when {
                isOutgoing -> "-"
                isIncoming -> "+"
                else -> ""
            }

            val colorAttr = when {
                isOutgoing -> R.attr.colorTransactionNegative
                isIncoming -> R.attr.colorTransactionPositive
                else -> null
            }

            if (colorAttr != null) {
                val typedArray = ctx.obtainStyledAttributes(intArrayOf(colorAttr))
                val color = typedArray.getColor(
                    0,
                    ContextCompat.getColor(ctx, android.R.color.white)
                )
                typedArray.recycle()
                textAmount.setTextColor(color)
            }

            textAmount.text = "$sign${nf.format(tx.amount)} ${tx.currency}"
        }
    }
}
