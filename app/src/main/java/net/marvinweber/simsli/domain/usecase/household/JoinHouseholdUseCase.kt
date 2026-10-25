package net.marvinweber.simsli.domain.usecase.household

import net.marvinweber.simsli.data.repository.HouseholdRepository
import net.marvinweber.simsli.data.sync.SyncManager
import javax.inject.Inject

class JoinHouseholdUseCase @Inject constructor(
    private val householdRepository: HouseholdRepository,
    private val syncManager: SyncManager
) {
    suspend operator fun invoke(inviteCode: String): Result<Unit> {
        val cleanCode = inviteCode.trim()
        if (cleanCode.isBlank()) {
            return Result.failure(IllegalArgumentException("Invite code cannot be empty"))
        }

        val joinResult = householdRepository.joinHousehold(cleanCode)
        if (joinResult.isSuccess) {
            syncManager.syncNow("join")
        }
        return joinResult
    }
}
