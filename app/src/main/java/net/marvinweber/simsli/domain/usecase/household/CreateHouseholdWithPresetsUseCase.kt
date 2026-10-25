package net.marvinweber.simsli.domain.usecase.household

import kotlinx.coroutines.flow.first
import net.marvinweber.simsli.data.repository.CategoryRepository
import net.marvinweber.simsli.data.repository.HouseholdRepository
import net.marvinweber.simsli.domain.model.Category
import net.marvinweber.simsli.domain.model.Household
import net.marvinweber.simsli.ui.screens.onboarding.CategoryPresets
import java.time.Instant
import java.util.UUID
import javax.inject.Inject

class CreateHouseholdWithPresetsUseCase @Inject constructor(
    private val householdRepository: HouseholdRepository,
    private val categoryRepository: CategoryRepository,
    private val categoryPresets: CategoryPresets
) {
    suspend operator fun invoke(name: String, usePresets: Boolean): Result<Household> {
        // Retry-safety: a previous attempt may have created the household
        // before a category insert failed — reuse it instead of duplicating.
        val existing = householdRepository.getHousehold().first()
        val household = if (existing != null) {
            existing
        } else {
            val created = householdRepository.createHousehold(name)
            if (created.isFailure) return created
            created.getOrThrow()
        }

        if (usePresets && categoryRepository.getCategoriesByHousehold(household.id).first().isEmpty()) {
            categoryPresets.resolved().forEachIndexed { index, (presetName, emoji) ->
                val now = Instant.now()
                val result = categoryRepository.createCategory(
                    Category(
                        id = UUID.randomUUID().toString(),
                        householdId = household.id,
                        name = presetName,
                        emoji = emoji,
                        sortOrder = 1000f * (index + 1),
                        createdAt = now,
                        updatedAt = now
                    )
                )
                if (result.isFailure) {
                    return Result.failure(result.exceptionOrNull() ?: Exception("Category creation failed"))
                }
            }
        }

        return Result.success(household)
    }
}
