@file:OptIn(ExperimentalMaterial3Api::class)

package io.ak1.paper.feature.search

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.navigation.NavController
import io.ak1.paper.core.ui.Destinations
import io.ak1.paper.core.ui.NotesListComponent
import io.ak1.paper.core.ui.PaperIconButton
import io.ak1.paper.core.ui.R
import org.koin.compose.viewmodel.koinViewModel

@Composable
fun SearchScreen(navController: NavController) {
    val viewModel = koinViewModel<SearchViewModel>()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val focus = remember { mutableStateOf(true) }
    val query = rememberSaveable { mutableStateOf("") }
    val scrollState = rememberLazyListState()
    val results by viewModel.results.collectAsState()

    LaunchedEffect(navController) {
        focus.value = true
        keyboard?.show()
        focusRequester.requestFocus()
    }

    Scaffold(
        topBar = {
            TextField(
                value = query.value,
                singleLine = true,
                onValueChange = {
                    query.value = it
                    viewModel.onEvent(SearchEvent.SetQuery(it))
                },
                placeholder = { Text(text = "Search", style = MaterialTheme.typography.headlineSmall) },
                leadingIcon = {
                    PaperIconButton(id = R.drawable.ic_back) { navController.navigateUp() }
                },
                trailingIcon = {
                    if (query.value.isNotEmpty()) {
                        PaperIconButton(id = R.drawable.ic_x) {
                            query.value = ""
                            viewModel.onEvent(SearchEvent.SetQuery(""))
                        }
                    }
                },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions { keyboard?.hide() },
                textStyle = MaterialTheme.typography.headlineSmall,
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .focusRequester(focusRequester)
                    .onFocusChanged { focusState ->
                        if (focus.value != focusState.isFocused) {
                            focus.value = focusState.isFocused
                            if (!focusState.isFocused && focus.value) {
                                keyboard?.hide()
                                navController.navigateUp()
                            }
                        }
                    },
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.background,
                    unfocusedContainerColor = MaterialTheme.colorScheme.background,
                    disabledContainerColor = MaterialTheme.colorScheme.background,
                    focusedIndicatorColor = MaterialTheme.colorScheme.background,
                    unfocusedIndicatorColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        NotesListComponent(
            notes = results,
            isEmpty = results.isEmpty(),
            headerColor = MaterialTheme.colorScheme.onPrimary,
            scrollState = scrollState,
            padding = padding,
            onClick = {
                focus.value = false
                viewModel.onEvent(SearchEvent.OpenNote(it.note.noteId))
                navController.navigate(Destinations.NOTE_ROUTE)
            },
        )
    }
}
