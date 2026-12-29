package com.virdim.zikir.ui

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.virdim.zikir.AppContainer

@Composable
fun AppNavigation(container: AppContainer) {
    val nav = rememberNavController()
    // İçe aktarma ekranları aynı taslağı paylaştığı için ViewModel etkinlik kapsamındadır.
    val importer: ImportViewModel = viewModel(factory = viewModelFactory {
        initializer { ImportViewModel(container) }
    })
    val updates: UpdateViewModel = viewModel(factory = viewModelFactory {
        initializer { UpdateViewModel(container.updater) }
    })
    val idArgument = listOf(navArgument("id") { type = NavType.LongType })
    val back: () -> Unit = { nav.popBackStack() }

    UpdateDialogs(updates)
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        NavHost(nav, startDestination = "groups") {
            composable("groups") {
                GroupsScreen(
                    vm = viewModel(factory = viewModelFactory { initializer { GroupsViewModel(container) } }),
                    settings = container.settings,
                    updates = updates,
                    onOpen = { nav.navigate("sections/$it") },
                    onImport = { nav.navigate("import") },
                    onHistory = { nav.navigate("history") }
                )
            }
            composable("history") {
                HistoryScreen(
                    vm = viewModel(factory = viewModelFactory { initializer { GroupsViewModel(container) } }),
                    onBack = back
                )
            }
            composable("sections/{id}", arguments = idArgument) { entry ->
                val id = entry.arguments!!.getLong("id")
                SectionsScreen(
                    vm = viewModel(factory = viewModelFactory { initializer { SectionsViewModel(container, id) } }),
                    onBack = back,
                    onOpen = { nav.navigate("reader/$it") }
                )
            }
            composable("reader/{id}", arguments = idArgument) { entry ->
                val id = entry.arguments!!.getLong("id")
                val vm: ReaderViewModel = viewModel(factory = viewModelFactory {
                    initializer { ReaderViewModel(container, id) }
                })
                val group by vm.group.collectAsStateWithLifecycle()
                val edit: () -> Unit = { nav.navigate("items/$id") }
                // Başlık yüklenene kadar boş beklenir; iki ekran arasında titreme olmaz.
                group?.let {
                    if (it.isCounted) CounterScreen(vm, onBack = back, onEdit = edit)
                    else ReaderScreen(vm, onBack = back, onEdit = edit)
                }
            }
            composable("items/{id}", arguments = idArgument) { entry ->
                val id = entry.arguments!!.getLong("id")
                ItemsScreen(
                    vm = viewModel(factory = viewModelFactory { initializer { ReaderViewModel(container, id) } }),
                    onBack = back
                )
            }
            composable("import") {
                ImportScreen(
                    vm = importer,
                    onBack = back,
                    onPreview = { nav.navigate("preview") },
                    onBrowser = { nav.navigate("browser") }
                )
            }
            composable("browser") {
                BrowserScreen(vm = importer, onBack = back, onPreview = { nav.navigate("preview") })
            }
            composable("preview") {
                PreviewScreen(
                    vm = importer,
                    onBack = back,
                    onSaved = { nav.popBackStack("groups", inclusive = false) }
                )
            }
        }
    }
}
