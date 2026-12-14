package com.mohamedbenzraidi.proconnect.ui

import com.mohamedbenzraidi.proconnect.data.auth.ProfileSummary
import com.mohamedbenzraidi.proconnect.ui.home.HomeViewModel
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HomeViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeAuthRepository()

    @Test
    fun loadsProfile() = runTest(mainRule.dispatcher) {
        val viewModel = HomeViewModel(repository)
        advanceUntilIdle()

        assertEquals(ProfileSummary("Sara", "Test", "STUDENT"), viewModel.uiState.value.profile)
    }

    @Test
    fun logoutCallsRepository() = runTest(mainRule.dispatcher) {
        val viewModel = HomeViewModel(repository)

        viewModel.logout()
        advanceUntilIdle()

        assertEquals(1, repository.logoutCalls)
    }
}
