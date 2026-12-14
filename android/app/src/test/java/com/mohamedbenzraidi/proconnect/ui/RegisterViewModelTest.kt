package com.mohamedbenzraidi.proconnect.ui

import com.mohamedbenzraidi.proconnect.data.Role
import com.mohamedbenzraidi.proconnect.ui.register.RegisterViewModel
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RegisterViewModelTest {

    @get:Rule val mainRule = MainDispatcherRule()

    private val repository = FakeAuthRepository()
    private val viewModel = RegisterViewModel(repository)

    private fun fillValidForm(password: String = "password1") {
        viewModel.onFirstNameChange("Sara")
        viewModel.onLastNameChange("Test")
        viewModel.onEmailChange("sara@example.com")
        viewModel.onPasswordChange(password)
    }

    @Test
    fun shortPasswordRejectedLocally() = runTest(mainRule.dispatcher) {
        fillValidForm(password = "1234567")

        viewModel.submit()
        advanceUntilIdle()

        assertTrue(viewModel.uiState.value.fieldErrors.containsKey("password"))
        assertEquals(0, repository.registerCalls)
    }

    @Test
    fun sendsSelectedRole() = runTest(mainRule.dispatcher) {
        fillValidForm()
        viewModel.onRoleChange(Role.RECRUITER)

        viewModel.submit()
        advanceUntilIdle()

        assertEquals(Role.RECRUITER, repository.lastRegisterRole)
    }
}
