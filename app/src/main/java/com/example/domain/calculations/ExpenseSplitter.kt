package com.example.domain.calculations

import com.example.domain.models.Expense
import com.example.domain.models.ExpenseParticipant
import com.example.domain.models.SplitMethod
import kotlin.math.min

data class MemberBalance(
    val participantId: String,
    val participantName: String,
    val totalPaidMinor: Long,
    val totalShareMinor: Long,
    val netBalanceMinor: Long // Positive = to receive; Negative = owes
)

data class SuggestedTransfer(
    val fromParticipantId: String,
    val fromName: String,
    val toParticipantId: String,
    val toName: String,
    val amountMinor: Long
)

data class GroupExpenseSummary(
    val totalGroupExpenseMinor: Long,
    val totalPersonalExpenseMinor: Long,
    val memberBalances: List<MemberBalance>,
    val suggestedTransfers: List<SuggestedTransfer>
)

object ExpenseSplitter {

    /**
     * Splits [totalAmountMinor] equally among [participants], distributing any remainder paise
     * (1 minor unit each) to the first `remainder` participants so sum(shares) == totalAmountMinor.
     */
    fun splitEqually(
        expenseId: String,
        tripId: String,
        totalAmountMinor: Long,
        participants: List<Pair<String, String>> // (participantId, participantName)
    ): List<ExpenseParticipant> {
        if (totalAmountMinor <= 0L || participants.isEmpty()) return emptyList()
        val count = participants.size
        val baseShare = totalAmountMinor / count
        val remainder = (totalAmountMinor % count).toInt()
        return participants.mapIndexed { index, (pid, name) ->
            val share = baseShare + if (index < remainder) 1L else 0L
            ExpenseParticipant(
                expenseId = expenseId,
                tripId = tripId,
                participantId = pid,
                participantName = name,
                shareAmountMinor = share
            )
        }
    }

    /**
     * Validates and constructs custom splits. Returns failure if custom shares do not sum to total.
     */
    fun splitCustom(
        expenseId: String,
        tripId: String,
        totalAmountMinor: Long,
        customShares: List<Triple<String, String, Long>> // (participantId, name, amountMinor)
    ): Result<List<ExpenseParticipant>> {
        if (totalAmountMinor <= 0L) {
            return Result.failure(IllegalArgumentException("Expense amount must be greater than zero."))
        }
        if (customShares.isEmpty()) {
            return Result.failure(IllegalArgumentException("Select at least one participant."))
        }
        if (customShares.any { it.third < 0L }) {
            return Result.failure(IllegalArgumentException("Participant share cannot be negative."))
        }
        val sum = customShares.sumOf { it.third }
        if (sum != totalAmountMinor) {
            return Result.failure(
                IllegalArgumentException("Custom split total ($sum) does not match expense total ($totalAmountMinor).")
            )
        }
        return Result.success(
            customShares.filter { it.third > 0L }.map { (pid, name, share) ->
                ExpenseParticipant(
                    expenseId = expenseId,
                    tripId = tripId,
                    participantId = pid,
                    participantName = name,
                    shareAmountMinor = share
                )
            }
        )
    }

    /**
     * Computes exact member balances and minimizes settlement transfers using greedy matching
     * between highest creditor and highest debtor.
     */
    fun calculateGroupBalances(
        expenses: List<Expense>,
        participants: List<ExpenseParticipant>,
        allMembers: List<Pair<String, String>> // (memberId, memberName)
    ): GroupExpenseSummary {
        val nameById = mutableMapOf<String, String>()
        allMembers.forEach { (id, name) -> nameById[id] = name }
        expenses.forEach { if (it.payerId.isNotBlank()) nameById.putIfAbsent(it.payerId, it.payerName) }
        participants.forEach { if (it.participantId.isNotBlank()) nameById.putIfAbsent(it.participantId, it.participantName) }

        val paidMap = mutableMapOf<String, Long>()
        val shareMap = mutableMapOf<String, Long>()
        nameById.keys.forEach {
            paidMap[it] = 0L
            shareMap[it] = 0L
        }

        val participantsByExpense = participants.groupBy { it.expenseId }
        var totalShared = 0L
        var totalPersonal = 0L

        for (expense in expenses) {
            if (!expense.isShared || expense.splitMethod == SplitMethod.PERSONAL) {
                totalPersonal += expense.amountMinor
                continue
            }
            totalShared += expense.amountMinor
            if (expense.payerId.isNotBlank()) {
                paidMap[expense.payerId] = (paidMap[expense.payerId] ?: 0L) + expense.amountMinor
            }
            val expParts = participantsByExpense[expense.id].orEmpty()
            if (expParts.isNotEmpty()) {
                expParts.forEach { part ->
                    shareMap[part.participantId] = (shareMap[part.participantId] ?: 0L) + part.shareAmountMinor
                }
            } else if (allMembers.isNotEmpty()) {
                // Fallback equal split among all members if explicit participant rows weren't saved
                val generated = splitEqually(expense.id, expense.tripId, expense.amountMinor, allMembers)
                generated.forEach { part ->
                    shareMap[part.participantId] = (shareMap[part.participantId] ?: 0L) + part.shareAmountMinor
                }
            }
        }

        val balances = nameById.keys.map { id ->
            val paid = paidMap[id] ?: 0L
            val share = shareMap[id] ?: 0L
            MemberBalance(
                participantId = id,
                participantName = nameById[id] ?: "Member",
                totalPaidMinor = paid,
                totalShareMinor = share,
                netBalanceMinor = paid - share
            )
        }.sortedByDescending { it.netBalanceMinor }

        val transfers = minimizeTransfers(balances)

        return GroupExpenseSummary(
            totalGroupExpenseMinor = totalShared,
            totalPersonalExpenseMinor = totalPersonal,
            memberBalances = balances,
            suggestedTransfers = transfers
        )
    }

    fun minimizeTransfers(balances: List<MemberBalance>): List<SuggestedTransfer> {
        data class MutableNode(val id: String, val name: String, var amount: Long)

        val creditors = balances
            .filter { it.netBalanceMinor > 0L }
            .map { MutableNode(it.participantId, it.participantName, it.netBalanceMinor) }
            .sortedByDescending { it.amount }
            .toMutableList()

        val debtors = balances
            .filter { it.netBalanceMinor < 0L }
            .map { MutableNode(it.participantId, it.participantName, -it.netBalanceMinor) }
            .sortedByDescending { it.amount }
            .toMutableList()

        val transfers = mutableListOf<SuggestedTransfer>()
        var cIdx = 0
        var dIdx = 0

        while (cIdx < creditors.size && dIdx < debtors.size) {
            val creditor = creditors[cIdx]
            val debtor = debtors[dIdx]
            val settled = min(creditor.amount, debtor.amount)
            if (settled > 0L) {
                transfers.add(
                    SuggestedTransfer(
                        fromParticipantId = debtor.id,
                        fromName = debtor.name,
                        toParticipantId = creditor.id,
                        toName = creditor.name,
                        amountMinor = settled
                    )
                )
            }
            creditor.amount -= settled
            debtor.amount -= settled
            if (creditor.amount == 0L) cIdx++
            if (debtor.amount == 0L) dIdx++
        }

        return transfers
    }
}
