# Architecture

One page for someone new to the code: which modules there are, where the data is, and what happens in a
sync. The details are in the KDoc of the classes named here.

## Modules

There is one Gradle module, `app/`. Everything is under `com.github.aw00987.tokyosandwich`:

| Package | What it holds |
|---|---|
| root | `MainActivity`, and `TokyoSandwichApp`, which builds the app's singletons by hand (no DI library) |
| `core/` | encryption (`KeystoreCipher`), parsing and formatting |
| `core/data/` | the saved model (`UsageData`), the settings and sync files, export and import, and `ProviderRepository`, the sync every provider shares |
| `core/data/ledger/` | the cost tree and all bills behind one class, `LedgerRepository`; the tree's rules are pure functions in `CostTree.kt` |
| `core/ui/` | what the providers' screens share: view model, home card, charts, settings parts, error dialog |
| `water/`, `electricity/`, `gas/` | one provider each: `data/` (API client, login, processing, repository) and `ui/` (texts and colours, view model, settings page) |
| `cost/ui/` | the cost tab: the tree as a file manager, bills, recurring bills |
| `weather/` | `data/` (Google Weather API, places, the last weather) and `ui/` (forecast page, weather settings) |
| `calendar/` | Japan's public holidays, worked out from the law, and the calendar page |
| `widget/` | the home screen widget and what keeps it up to date |
| `home/ui/` | the home tab: the month picker and the cards |
| `ui/` | the app shell: tabs, settings, error dialogs, theme |

Calls go one way, and data comes back as `Flow`s that the screens collect:

```
Compose screen → ViewModel → repository → official API
                                       ↘ files and database on the device
```

The cost and home tabs have no API: their view models use `LedgerRepository` (and the home tab
`SettingsStore`, for its layout) directly.

## Where data is stored

Everything is in the app's private storage and excluded from system backups. There is no server.

| File | Contents | Class | Encrypted | If it is lost |
|---|---|---|---|---|
| `settings.json` | cost tree, recurring bills, chosen contracts, home layout | `SettingsStore` | no | user data, only an export brings it back |
| `cost.db` (Room) | every bill, typed in or synced, one row per cost and month | `LedgerRepository` | no | user data, only an export brings the user's own bills back |
| `provider_sync.json` | last sync's time, contracts and unbilled period; per-install ID | `SyncStore` | no | the next sync makes it again |
| `session` (Preferences) | water login, password, token | `WaterAccountStore` | yes | log in again |
| `electricity_data.enc` | TEPCO token and email, no password | `TepcoAccountStore` | yes | log in again |
| `gas_data.enc` | gas login, password, session cookies | `GasAccountStore` | yes | log in again |
| `weather.enc` | Google API key, places (name, address, coordinates), the selected one | `WeatherStore` | yes | enter them again |
| `weather_cache.json` | last weather of each place | `WeatherStore` | no | the next refresh makes it again |

Two things to know before changing any of this:

- **The tree and the bills are apart.** Bills name their cost by id, with no foreign key and no shared
  transaction. Every change goes through `LedgerRepository`, which holds one lock and writes the tree first.
  `LedgerRepository.startUp()` runs at every app start: it deletes bills that fit no cost (left by a change
  that stopped halfway) and adds the months recurring bills have reached.
- **A lost tree does not cost the user their bills.** If `settings.json` cannot be read, it is copied to
  `settings.json.damaged-<time>` and a default tree takes its place. The bills of the lost tree stay in
  the database (`AppSettings.keepsLostBills`), although no screen shows them, until an import replaces
  everything.

## A sync

A sync starts only when the user logs in, taps a provider's refresh button in the settings or picks
another contract. Bills are never synced in the background, and opening the
app reads only what is saved.

1. The view model calls the provider's repository. `ProviderRepository` runs the sync in the app-wide
   scope, so leaving the screen does not stop it, and never runs two of one provider at once.
2. **Session.** The saved session is used first. If it is missing or rejected, water logs in over its
   API and gas in a hidden WebView on the official page, both with the saved password. TEPCO cannot:
   the sync ends with `SyncError.LoginRequired`, and the user logs in on TEPCO's page.
3. **Fetch and process.** `fetch()` downloads the contracts and the billing history and turns them into
   `UsageData`: one `MonthlyRecord` per month, in whole yen, with a note saying how the figures were
   obtained. It never looks at saved data.
4. **Save.** `UsageStore.save` writes the records as bills of the provider's cost, then the rest to
   `provider_sync.json`. Months the service returned are written anew and older ones are kept, so the
   history outgrows what the service still offers. If the contract is not the saved one, the old
   months are replaced instead: two contracts or accounts are never mixed.
5. The screens follow by themselves: they collect `Flow`s over the files and the database. The home
   tab's totals (`LedgerRepository.monthTotals`) are computed from them, never stored.

If any step fails, the saved data stays as it was and the error is shown as a dialog. (Choosing another
contract or account deletes the previous one's data first, so then there is nothing to keep.)

## The home screen widget

`TimeWeatherWidget` is a plain `RemoteViews` widget. Time and date are `TextClock`s that the home screen
updates itself. `WidgetUpdates` does the rest: a periodic job (`WeatherJobService`, every half hour, only
while a widget is placed) fetches the current weather of the selected place, and an alarm that does not
wake the device redraws the widget at midnight and when the weather is an hour old, after which it is no
longer shown. `WeatherRepository` redraws the widget after every change of the places or the weather.
The widget has no background and no light or dark variant: its text and its picture (`widgetIcon`) are light
with a shadow, to be readable on any wallpaper.

The widget opens `MainActivity` with an action of its own; `AppRoot` then shows the calendar or the
forecast over the tabs. The forecast (two more requests) is fetched only for that page.

## Adding a provider

A new provider is a sibling package that supplies an API client, the processing into `UsageData`, a
`ProviderRepository` subclass, a `ProviderStyle` and a settings page. It also needs an entry wherever
the providers are listed: `ProviderKind`, `ProvidersSettings`, `SyncState`, `defaultTree()`,
`defaultHomeCards`, `TokyoSandwichApp`, `MainActivity` and the shell in `ui/`. The `when`s over
`ProviderKind` stop compiling until they know it.
