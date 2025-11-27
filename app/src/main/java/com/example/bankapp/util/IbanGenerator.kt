package com.example.bankapp.util

import kotlin.random.Random

object IbanGenerator {

    /**
     * Генерує IBAN у форматі України:
     * UA + 2 контрольні цифри + 6 цифр коду банку (260000) + 19 цифр рахунку
     * Наприклад: UA43 260000 0000000000012345678
     */
    fun generateIban(bankCode: String = "260000", accountNumber: String = randomAccountNumber()): String {
        val ctrl = Random.nextInt(10, 99) // контрольні цифри
        val acct = accountNumber.filter { it.isDigit() }.padStart(19, '0')
        return "UA${ctrl}${bankCode.take(6)}$acct"
    }

    /**
     * Генерує випадковий номер рахунку (19 цифр)
     */
    fun randomAccountNumber(): String {
        return (1..19).joinToString("") { Random.nextInt(0, 10).toString() }
    }

    /**
     * Генерує номер банківської картки (формат "8888 1234 5678 9012")
     * Префікс 8888 — наш умовний внутрішній ідентифікатор банку.
     */
    fun randomCardNumber(prefix: String = "8888"): String {
        val parts = mutableListOf(prefix)
        repeat(3) {
            parts.add((1..4).joinToString("") { Random.nextInt(0, 10).toString() })
        }
        return parts.joinToString(" ")
    }

}
