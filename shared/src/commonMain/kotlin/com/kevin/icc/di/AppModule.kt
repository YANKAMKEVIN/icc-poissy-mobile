package com.kevin.icc.di

import com.kevin.icc.core.auth.BiometricAuthenticator
import com.kevin.icc.core.auth.createBiometricAuthenticator
import com.kevin.icc.core.config.defaultApiBaseUrl
import com.kevin.icc.core.error.GlobalErrorBus
import com.kevin.icc.core.platform.ConnectivityObserver
import com.kevin.icc.core.platform.HapticFeedback
import com.kevin.icc.core.platform.ScanSounds
import com.kevin.icc.core.platform.SwitchableScanSounds
import com.kevin.icc.core.platform.createScanSounds
import com.kevin.icc.core.platform.LocationProvider
import com.kevin.icc.core.platform.createConnectivityObserver
import com.kevin.icc.core.platform.createHapticFeedback
import com.kevin.icc.core.platform.createLocationProvider
import com.kevin.icc.core.session.RealTokenProvider
import com.kevin.icc.core.session.SessionPersistence
import com.kevin.icc.core.session.SessionStore
import com.kevin.icc.core.session.TokenStorage
import com.kevin.icc.core.settings.AppSettings
import com.kevin.icc.core.settings.createAppSettings
import com.kevin.icc.data.api.IccRemoteDataSource
import com.kevin.icc.data.api.TokenProvider
import com.kevin.icc.data.api.createIccHttpClient
import com.kevin.icc.data.offline.ScanQueue
import com.kevin.icc.data.repository.AttendanceRepository
import com.kevin.icc.data.repository.AuthRepository
import com.kevin.icc.data.repository.NavetteRepository
import com.kevin.icc.ui.attendance.CheckInViewModel
import com.kevin.icc.ui.attendance.MonitoringLiveViewModel
import com.kevin.icc.ui.attendance.MonitoringViewModel
import com.kevin.icc.ui.attendance.ServicesViewModel
import com.kevin.icc.ui.attendance.StatsViewModel
import com.kevin.icc.ui.attendance.WeekSummaryViewModel
import com.kevin.icc.ui.auth.LoginViewModel
import com.kevin.icc.ui.navette.admin.AdminShuttlesViewModel
import com.kevin.icc.ui.navette.driver.DriverViewModel
import com.kevin.icc.ui.navette.passenger.PassengerViewModel
import com.kevin.icc.ui.root.RootViewModel
import io.ktor.client.HttpClient
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

val appModule: Module = module {
    // Config / session
    single { defaultApiBaseUrl() }
    single<SessionPersistence> { TokenStorage() }
    single<AppSettings> { createAppSettings() }
    single { SessionStore(get()) }
    single<TokenProvider> { RealTokenProvider(get()) }
    single { GlobalErrorBus() }

    // Network
    single<HttpClient> { createIccHttpClient(baseUrl = get(), tokenProvider = get(), errorBus = get()) }
    single { IccRemoteDataSource(get(), get()) }

    // Platform
    single<LocationProvider> { createLocationProvider() }
    single<HapticFeedback> { createHapticFeedback() }
    single<ScanSounds> { SwitchableScanSounds(createScanSounds()) { get<AppSettings>().isScanSoundEnabled() } }
    single<ConnectivityObserver> { createConnectivityObserver() }
    single<BiometricAuthenticator> { createBiometricAuthenticator() }

    // Repositories
    single { AuthRepository(get(), get()) }
    single { NavetteRepository(get()) }
    single { AttendanceRepository(get()) }
    single { ScanQueue(get(), get(), store = com.kevin.icc.data.offline.SettingsPendingScanStore(get())) }

    // ViewModels
    viewModel { RootViewModel(get(), get(), get(), get(), get(), get()) }
    viewModel { LoginViewModel(get()) }
    viewModel { com.kevin.icc.ui.profile.ProfileViewModel(get()) }
    viewModel { com.kevin.icc.ui.profile.ChangePasswordViewModel(get()) }
    viewModel { PassengerViewModel(get()) }
    viewModel { DriverViewModel(get(), get()) }
    viewModel { AdminShuttlesViewModel(get()) }
    viewModel { ServicesViewModel(get()) }
    viewModel { StatsViewModel(get()) }
    viewModel { MonitoringLiveViewModel(get()) }
    viewModel { (services: List<com.kevin.icc.domain.model.Service>) -> WeekSummaryViewModel(services, get()) }
    viewModel { (serviceId: Int) -> CheckInViewModel(serviceId, get(), get(), get(), get()) }
    viewModel { (serviceId: Int) -> MonitoringViewModel(serviceId, get()) }
}
