package com.mohamedbenzraidi.proconnect.ui.auth

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mohamedbenzraidi.proconnect.ui.login.LoginScreen
import com.mohamedbenzraidi.proconnect.ui.register.RegisterScreen

private const val LOGIN = "login"
private const val REGISTER = "register"

/** Parcours de l'utilisateur déconnecté. Il n'y a pas de route vers l'accueil : c'est la session qui décide. */
@Composable
fun AuthNavHost(modifier: Modifier = Modifier) {
    val navController = rememberNavController()

    NavHost(navController = navController, startDestination = LOGIN, modifier = modifier) {
        composable(LOGIN) {
            LoginScreen(onNavigateToRegister = { navController.navigate(REGISTER) })
        }
        composable(REGISTER) {
            RegisterScreen(onNavigateToLogin = { navController.popBackStack(LOGIN, inclusive = false) })
        }
    }
}
