package net.marvinweber.simsli.domain.usecase.list

import javax.inject.Inject
import net.marvinweber.simsli.data.repository.ListEntryRepository

class ToggleListEntryDoneUseCase @Inject constructor(
    private val listEntryRepository: ListEntryRepository
) {
    suspend operator fun invoke(listEntryId: String, done: Boolean): Result<Unit> {
        return listEntryRepository.updateListEntryDoneStatus(listEntryId, done)
    }
}
