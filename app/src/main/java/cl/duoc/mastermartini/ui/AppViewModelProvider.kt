package cl.duoc.mastermartini.ui

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import cl.duoc.mastermartini.MasterMartiniApp
import cl.duoc.mastermartini.ui.screens.account.AccountViewModel
import cl.duoc.mastermartini.ui.screens.admin.AdminAdvisoryViewModel
import cl.duoc.mastermartini.ui.screens.admin.AdminContentEditViewModel
import cl.duoc.mastermartini.ui.screens.admin.AdminContentListViewModel
import cl.duoc.mastermartini.ui.screens.admin.AdminHomeViewModel
import cl.duoc.mastermartini.ui.screens.admin.AdminOrdersViewModel
import cl.duoc.mastermartini.ui.screens.account.AddressesViewModel
import cl.duoc.mastermartini.ui.screens.account.EditProfileViewModel
import cl.duoc.mastermartini.ui.screens.auth.LoginViewModel
import cl.duoc.mastermartini.ui.screens.auth.RegisterViewModel
import cl.duoc.mastermartini.ui.screens.catalog.CatalogViewModel
import cl.duoc.mastermartini.ui.screens.catalog.ProductReviewsViewModel
import cl.duoc.mastermartini.ui.screens.catalog.QuoteFormViewModel
import cl.duoc.mastermartini.ui.screens.home.HomeViewModel
import cl.duoc.mastermartini.ui.screens.learn.LearnDetailViewModel
import cl.duoc.mastermartini.ui.screens.learn.LearnViewModel
import cl.duoc.mastermartini.ui.screens.learn.WorldDessertDetailViewModel
import cl.duoc.mastermartini.ui.screens.learn.WorldDessertsViewModel
import cl.duoc.mastermartini.ui.screens.assistant.AssistantViewModel
import cl.duoc.mastermartini.ui.screens.services.BookingViewModel
import cl.duoc.mastermartini.ui.screens.services.ServicesViewModel

/** Fábrica única de ViewModels: les entrega los repositorios del AppContainer. */
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer { MainViewModel(container().settings) }
        initializer { RegisterViewModel(container().users, container().regions) }
        initializer { LoginViewModel(container().users) }
        initializer { HomeViewModel(container().users, container().content, container().classes, container().reservations, container().settings) }
        initializer { LearnViewModel(createSavedStateHandle(), container().content, container().settings) }
        initializer { LearnDetailViewModel(createSavedStateHandle(), container().content, container().products, container().settings) }
        initializer { CatalogViewModel(container().products, container().quotes, container().favorites) }
        initializer { QuoteFormViewModel(
                container().users, container().quotes, container().products, container().regions, container().notifications,
                container().classes, container().reservations, container().addresses,
            ) }
        initializer { ServicesViewModel(container().content, container().classes, container().reservations, container().notifications, container().settings) }
        initializer {
            BookingViewModel(createSavedStateHandle(), container().content, container().users, container().reservations, container().notifications)
        }
        initializer {
            AccountViewModel(
                container().users, container().content, container().quotes,
                container().reservations, container().settings,
                container().addresses, container().favorites, container().products,
            )
        }
        initializer { EditProfileViewModel(container().users) }
        initializer { ProductReviewsViewModel(createSavedStateHandle(), container().products, container().users, container().reviews) }
        initializer { WorldDessertsViewModel(container().worldRecipes, container().products) }
        initializer { WorldDessertDetailViewModel(createSavedStateHandle(), container().worldRecipes, container().products) }
        initializer { AddressesViewModel(container().users, container().addresses, container().regions) }
        initializer { AssistantViewModel(container().assistant) }
        // Panel de administración
        initializer { AdminHomeViewModel(container().adminOrders, container().adminContent, container().adminAdvisories) }
        initializer { AdminOrdersViewModel(container().adminOrders) }
        initializer { AdminContentListViewModel(container().adminContent) }
        initializer { AdminContentEditViewModel(createSavedStateHandle(), container().adminContent, container().products) }
        initializer { AdminAdvisoryViewModel(container().adminAdvisories) }
    }
}

private fun CreationExtras.container() = (this[APPLICATION_KEY] as MasterMartiniApp).container
