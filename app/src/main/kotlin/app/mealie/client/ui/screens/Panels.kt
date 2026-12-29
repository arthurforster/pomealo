package app.mealie.client.ui.screens

import androidx.compose.runtime.Composable
import app.mealie.client.ui.Route
import app.mealie.client.ui.Route.Sub

/** Verteiler für alle Verwaltungsseiten. */
@Composable
fun PanelScreen(r: Route.Panel) =
    when (r.sub) {
        Sub.Timeline -> TimelineScreen(r)
        Sub.Reports -> ReportsScreen(r.id)
        Sub.Report -> ReportScreen(r.id)
        Sub.Data -> DataScreen(DataKind.valueOf(r.id))
        Sub.Recipes -> RecipesScreen(r)
        Sub.Exports -> ExportsScreen()
        Sub.Rules -> RulesScreen()
        Sub.Rule -> RuleScreen(r.id)
        Sub.Calendar -> CalendarScreen()
        Sub.Order -> LabelOrderScreen(r.id)
        Sub.Sorting -> SortingHub()
        Sub.Books -> BooksScreen()
        Sub.Book -> BookEditScreen(r.id)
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
        Sub.User -> UserScreen(r.id.ifEmpty { null })
        Sub.Households -> HouseholdsScreen()
        Sub.HouseholdEdit -> HouseholdEditScreen(r.id)
        Sub.Groups -> GroupsScreen()
        Sub.Backups -> BackupsScreen()
        Sub.Maintenance -> MaintenanceScreen()
        Sub.Server -> ServerScreen()
    }
