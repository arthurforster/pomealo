package app.mealie.client.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import app.mealie.client.R
import app.mealie.client.data.RecipeQuery
import app.mealie.client.data.Sort
import app.mealie.client.data.Store
import app.mealie.client.data.readable
import app.mealie.client.ui.LocalApp
import app.mealie.client.ui.LocalNav
import app.mealie.client.ui.Route
import app.mealie.client.ui.components.DishCard
import app.mealie.client.ui.components.Empty
import app.mealie.client.ui.components.Pinned
import app.mealie.client.ui.components.text
import app.mealie.client.ui.motion.Entrance
import app.mealie.client.ui.motion.enter
import app.mealie.client.ui.motion.written
import app.mealie.client.ui.theme.Ic

class BookVm(store: Store, slug: String) : ViewModel() {
    val pager =
        RecipePager(store, viewModelScope).also {
            it.load(RecipeQuery(cookbook = slug, sort = Sort.Name))
        }
    val entrance = Entrance()
}

/** The recipes of one cookbook. */
@Composable
fun BookScreen(book: Route.Book) {
    val app = LocalApp.current
    val nav = LocalNav.current
    val c = MaterialTheme.colorScheme
    val vm = viewModel(key = book.slug) { BookVm(app.store, book.slug) }
    val grid = rememberLazyStaggeredGridState()
    Pinned(book.name, grid, onBack = { nav.back() }) { top ->
        LazyVerticalStaggeredGrid(
            StaggeredGridCells.Adaptive(160.dp),
            Modifier.fillMaxSize(),
            grid,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = top, bottom = 60.dp),
            verticalItemSpacing = 16.dp,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (book.description.isNotBlank())
                item("h", span = StaggeredGridItemSpan.FullLine) {
                    Text(
                        book.description,
                        Modifier.padding(start = 4.dp),
                        c.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.written,
                    )
                }
            if (vm.pager.items.isEmpty() && !vm.pager.loading)
                item("e", span = StaggeredGridItemSpan.FullLine) {
                    Empty(
                        Ic.BookOpen,
                        stringResource(R.string.book_empty),
                        vm.pager.error?.readable()?.text()
                            ?: stringResource(R.string.book_empty_text),
                    )
                }
            itemsIndexed(vm.pager.items, { _, recipe -> recipe.id }) { i, recipe ->
                if (i == vm.pager.items.lastIndex) LaunchedEffect(recipe.id) { vm.pager.more() }
                DishCard(recipe, "book", Modifier.enter(vm.entrance, recipe.id, i), ratio(i))
            }
        }
    }
}
