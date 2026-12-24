package com.github.aw00987.tokyosandwich

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.github.aw00987.tokyosandwich.cost.ui.CostViewModel
import com.github.aw00987.tokyosandwich.electricity.ui.ElectricityViewModel
import com.github.aw00987.tokyosandwich.gas.ui.GasViewModel
import com.github.aw00987.tokyosandwich.home.ui.HomeViewModel
import com.github.aw00987.tokyosandwich.ui.AppRoot
import com.github.aw00987.tokyosandwich.ui.BackupViewModel
import com.github.aw00987.tokyosandwich.ui.WidgetPage
import com.github.aw00987.tokyosandwich.ui.theme.TokyoSandwichTheme
import com.github.aw00987.tokyosandwich.water.ui.WaterViewModel
import com.github.aw00987.tokyosandwich.weather.data.PlaceSearch
import com.github.aw00987.tokyosandwich.weather.ui.WeatherViewModel

class MainActivity : ComponentActivity() {
    private val app get() = application as TokyoSandwichApp

    private val waterViewModel: WaterViewModel by viewModels {
        viewModelFactory { initializer { WaterViewModel(app.waterRepository) } }
    }

    private val electricityViewModel: ElectricityViewModel by viewModels {
        viewModelFactory { initializer { ElectricityViewModel(app.electricityRepository) } }
    }

    private val gasViewModel: GasViewModel by viewModels {
        viewModelFactory { initializer { GasViewModel(app.gasRepository) } }
    }

    private val backupViewModel: BackupViewModel by viewModels {
        viewModelFactory { initializer { BackupViewModel(app.backup, contentResolver) } }
    }

    private val costViewModel: CostViewModel by viewModels {
        viewModelFactory { initializer { CostViewModel(app.ledger, createSavedStateHandle()) } }
    }

    private val homeViewModel: HomeViewModel by viewModels {
        viewModelFactory {
            initializer {
                HomeViewModel(app.ledger, app.settings, createSavedStateHandle())
            }
        }
    }

    private val weatherViewModel: WeatherViewModel by viewModels {
        viewModelFactory {
            initializer {
                WeatherViewModel(app.weatherRepository, PlaceSearch(app), app.appScope)
            }
        }
    }

    /** The page the widget opened, over the tabs; null shows the tabs. */
    private var widgetPage by mutableStateOf<WidgetPage?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetPage = if (savedInstanceState == null) {
            pageOf(intent)
        } else {
            savedInstanceState.getString(WIDGET_PAGE)?.let(WidgetPage::valueOf)
        }
        enableEdgeToEdge()
        setContent {
            TokyoSandwichTheme {
                AppRoot(
                    waterViewModel,
                    electricityViewModel,
                    gasViewModel,
                    costViewModel,
                    homeViewModel,
                    backupViewModel,
                    weatherViewModel,
                    widgetPage = widgetPage,
                    onShowTabs = { widgetPage = null },
                    // Back to the home screen, where the widget was tapped.
                    onLeaveWidgetPage = {
                        widgetPage = null
                        moveTaskToBack(true)
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // An intent of the launcher closes the widget's page: the app shows its tabs.
        widgetPage = pageOf(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(WIDGET_PAGE, widgetPage?.name)
    }

    private fun pageOf(intent: Intent): WidgetPage? = when (intent.action) {
        ACTION_OPEN_CALENDAR -> WidgetPage.Calendar
        ACTION_OPEN_WEATHER -> WidgetPage.Weather
        else -> null
    }

    companion object {
        const val ACTION_OPEN_CALENDAR = "com.github.aw00987.tokyosandwich.OPEN_CALENDAR"
        const val ACTION_OPEN_WEATHER = "com.github.aw00987.tokyosandwich.OPEN_WEATHER"
        private const val WIDGET_PAGE = "widgetPage"
    }
}
