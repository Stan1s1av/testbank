package com.example.bankapp.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.bankapp.R
import com.example.bankapp.model.Account
import com.example.bankapp.model.Card

// Обгортка: картка + її рахунок
data class CardWithAccount(
    val card: Card,
    val account: Account
)

class CardPagerAdapter(
    items: List<CardWithAccount>,
    private val onAddCardClick: () -> Unit,
    private val onCardClick: (CardWithAccount) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val TYPE_CARD = 0
    private val TYPE_ADD = 1

    private val data: MutableList<CardWithAccount> = items.toMutableList()

    /** Оновити список карток */
    fun submit(newItems: List<CardWithAccount>) {
        data.clear()
        data.addAll(newItems)
        notifyDataSetChanged()
    }

    /** Повертає елемент (або null, якщо це сторінка "Відкрити картку") */
    fun getCardWithAccount(position: Int): CardWithAccount? {
        return if (position in 0 until data.size) data[position] else null
    }

    override fun getItemCount(): Int = data.size + 1 // +1 — сторінка “Відкрити картку”

    override fun getItemViewType(position: Int): Int =
        if (position < data.size) TYPE_CARD else TYPE_ADD

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inf = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_CARD) {
            CardViewHolder(inf.inflate(R.layout.item_card, parent, false))
        } else {
            AddCardViewHolder(inf.inflate(R.layout.item_card_add, parent, false), onAddCardClick)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is CardViewHolder && position < data.size) {
            val cwa = data[position]
            holder.bind(cwa.card)
            // 🔹 відкриття деталей картки
            holder.itemView.setOnClickListener {
                onCardClick(cwa)
            }
        }
    }

    // ---- ViewHolders ----

    class CardViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        private val textCardNumber: TextView = view.findViewById(R.id.textCardNumber)
        private val textCardType: TextView = view.findViewById(R.id.textCardType)

        fun bind(card: Card) {
            textCardNumber.text = maskCardNumber(card.cardNumber)
            textCardType.text = localizedType(card.cardType, itemView)
        }

        private fun maskCardNumber(number: String): String {
            val digits = number.filter { it.isDigit() }
            return if (digits.length >= 8) {
                "${digits.take(4)} **** **** ${digits.takeLast(4)}"
            } else number
        }

        private fun localizedType(type: String, view: View): CharSequence {
            // Можеш замапити на ресурси, якщо потрібно i18n
            return when (type.uppercase()) {
                "DEBIT"   -> view.context.getString(R.string.card_type_debit)   // або "DEBIT"
                "CREDIT"  -> view.context.getString(R.string.card_type_credit)  // або "CREDIT"
                "DEPOSIT" -> view.context.getString(R.string.card_type_deposit) // або "DEPOSIT"
                else      -> type
            }
        }
    }

    class AddCardViewHolder(view: View, onAddCardClick: () -> Unit) :
        RecyclerView.ViewHolder(view) {

        init {
            view.findViewById<Button?>(R.id.buttonAddCard)?.setOnClickListener { onAddCardClick() }
            // Клік по всій “картці додавання”:
            view.setOnClickListener { onAddCardClick() }
        }
    }


}
