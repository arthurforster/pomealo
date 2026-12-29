package app.mealie.client.ui.screens

import androidx.compose.runtime.Composable
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub

/** Picks the page for every administration route. */
@Composable
fun PanelScreen(route: Route.Panel) =
    when (route.sub) {
        Sub.Timeline -> TimelineScreen(route)
        Sub.Reports -> ReportsScreen(route.id)
        Sub.Report -> ReportScreen(route.id)
        Sub.Data -> DataScreen(DataKind.valueOf(route.id))
        Sub.Recipes -> RecipesScreen(route)
        Sub.Exports -> ExportsScreen()
        Sub.Rules -> RulesScreen()
        Sub.Rule -> RuleScreen(route.id)
        Sub.Calendar -> CalendarScreen()
        Sub.Order -> LabelOrderScreen(route.id)
        Sub.Sorting -> SortingHub()
        Sub.Books -> BooksScreen()
        Sub.Book -> BookEditScreen(route.id)
        Sub.Profile -> ProfileScreen()
        Sub.Tokens -> TokensScreen()
        Sub.Home -> HomeHub()
        Sub.Members -> MembersScreen()
        Sub.Household -> HouseholdScreen()
        Sub.GroupPrefs -> GroupPrefsScreen()
        Sub.Prompts -> PromptsScreen()
        Sub.Automation -> AutomationHub()
        Sub.Notifiers -> NotifiersScreen()
        Sub.Webhooks -> WebhooksScreen()
        Sub.Actions -> ActionsScreen()
        Sub.Import -> ImportScreen()
        Sub.Admin -> AdminHub()
        Sub.Users -> UsersScreen()
        Sub.User -> UserScreen(route.id.ifEmpty { null })
        Sub.Households -> HouseholdsScreen()
        Sub.HouseholdEdit -> HouseholdEditScreen(route.id)
        Sub.Groups -> GroupsScreen()
        Sub.Backups -> BackupsScreen()
        Sub.Maintenance -> MaintenanceScreen()
        Sub.Server -> ServerScreen()
    }
