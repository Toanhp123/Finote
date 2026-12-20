package io.github.toanhp123.finote.data.search.local.dao

import androidx.room3.RoomRawQuery
import io.github.toanhp123.finote.domain.search.model.SearchCriteria

/**
 * The search query. Every user value is a bound `?`, never joined into the SQL text; a clause is added only when its
 * criterion is set, so an empty set never makes `IN ()`.
 */
fun searchSql(criteria: SearchCriteria): RoomRawQuery {
    val clauses = mutableListOf("t.deletedAt IS NULL")
    val args = mutableListOf<Any>()

    criteria.matchExpression?.let { match ->
        val text = "t.id IN (SELECT transactionId FROM transaction_fts WHERE transaction_fts MATCH ?)"
        args += match
        if (criteria.amount == null) {
            clauses += text
        } else {
            clauses += "($text OR t.amount = ?)"
            args += criteria.amount
        }
    }
    criteria.startInclusive?.let {
        clauses += "t.timestamp >= ?"
        args += it
    }
    criteria.endExclusive?.let {
        clauses += "t.timestamp < ?"
        args += it
    }
    criteria.accountId?.let {
        clauses += "(t.accountId = ? OR (t.type = 'TRANSFER' AND t.toAccountId = ?))"
        args += it
        args += it
    }
    if (criteria.categoryIds.isNotEmpty()) {
        clauses += "t.categoryId IN (${placeholders(criteria.categoryIds.size)})"
        args.addAll(criteria.categoryIds)
    }
    if (criteria.tagIds.isNotEmpty()) {
        clauses +=
            "EXISTS (SELECT 1 FROM transaction_tag_cross_ref r WHERE r.transactionId = t.id " +
            "AND r.tagId IN (${placeholders(criteria.tagIds.size)}))"
        args.addAll(criteria.tagIds)
    }

    val sql =
        "SELECT t.* FROM transactions t WHERE ${clauses.joinToString(" AND ")} " +
            "ORDER BY t.timestamp DESC, t.createdAt DESC, t.id DESC"
    return RoomRawQuery(sql) { statement ->
        args.forEachIndexed { index, arg ->
            when (arg) {
                is Long -> statement.bindLong(index + 1, arg)
                else -> statement.bindText(index + 1, arg as String)
            }
        }
    }
}

private fun placeholders(count: Int) = List(count) { "?" }.joinToString(", ")
