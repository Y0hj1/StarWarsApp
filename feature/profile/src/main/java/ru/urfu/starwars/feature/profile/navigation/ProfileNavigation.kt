package ru.urfu.starwars.feature.profile.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import kotlinx.serialization.Serializable
import ru.urfu.starwars.feature.profile.presentation.edit.EditProfileScreen
import ru.urfu.starwars.feature.profile.presentation.view.ProfileScreen

/** Граф вкладки «Профиль» — его app подключает в свой NavHost и в нижнюю навигацию. */
@Serializable
data object ProfileGraph

@Serializable
internal data object ProfileRoute

@Serializable
internal data object EditProfileRoute

fun NavGraphBuilder.profileGraph(navController: NavController) {
    navigation<ProfileGraph>(startDestination = ProfileRoute) {
        composable<ProfileRoute> {
            ProfileScreen(onEditClick = { navController.navigate(EditProfileRoute) })
        }
        composable<EditProfileRoute> {
            EditProfileScreen(
                onBack = { navController.popBackStack() },
                onSaved = { navController.popBackStack() },
            )
        }
    }
}
