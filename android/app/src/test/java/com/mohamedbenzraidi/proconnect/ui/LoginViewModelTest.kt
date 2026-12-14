package com.mohamedbenzraidi.proconnect.ui

import com.mohamedbenzraidi.proconnect.data.ApiResult
import com.mohamedbenzraidi.proconnect.ui.login.LoginViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeAuthRepository()
    private val viewModel = LoginViewModel(repository)

    private fun fillValidForm() {
        viewModel.onEmailChange("sara@example.com")
        viewModel.onPasswordChange("password1")
    }

    @Test
    fun blankFieldsShowErrorsWithoutCall() = runTest(mainRule.dispatcher) {
        viewModel.submit()
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state.fieldErrors.containsKey("email"))
        assertTrue(state.fieldErrors.containsKey("password"))
        assertEquals(0, repository.loginCalls)
    }

    @Test
    fun submitIgnoredWhileLoading() = runTest(mainRule.dispatcher) {
        repository.loginGate = CompletableDeferred()
        fillValidForm()

        viewModel.submit()
        advanceUntilIdle()
        assertTrue(viewModel.uiState.value.isLoading)
        viewModel.submit()
        advanceUntilIdle()
        repository.loginGate!!.complete(Unit)
        advanceUntilIdle()

        assertEquals(1, repository.loginCalls)
    }

    @Test
    fun failureShowsMessage() = runTest(mainRule.dispatcher) {
        repository.loginResult = ApiResult.Failure("Email ou mot de passe incorrect")
        fillValidForm()

        viewModel.submit()
        advanceUntilIdle()

        assertEquals("Email ou mot de passe incorrect", viewModel.uiState.value.error)
        assertFalse(viewModel.uiState.value.isLoading)
    }
}
