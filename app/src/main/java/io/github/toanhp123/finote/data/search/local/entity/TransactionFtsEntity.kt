package io.github.toanhp123.finote.data.search.local.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.Fts4
import androidx.room3.FtsOptions
import androidx.room3.PrimaryKey

/**
 * The search index of `transactions`. Only the SQL triggers in `TransactionFtsTriggers.kt` write it, so no DAO has an
 * insert. [docId] is the rowid of the `transactions` row; [body] is the folded merchant and note.
 */
@Fts4(
    tokenizer = FtsOptions.TOKENIZER_UNICODE61,
    tokenizerArgs = ["remove_diacritics=2"],
    notIndexed = ["transactionId"],
)
@Entity(tableName = "transaction_fts")
data class TransactionFtsEntity(
    @PrimaryKey @ColumnInfo(name = "rowid") val docId: Long,
    val transactionId: String,
    val body: String,
) {
    // The body holds the merchant and the note, which must never reach a log or crash report.
    override fun toString() = "TransactionFtsEntity(docId=$docId)"
}
