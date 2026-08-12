package com.bitirmeprojesi.universitynet.ui.home.admin.yapi

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Inbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminCoral
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminIndigo
import com.bitirmeprojesi.universitynet.ui.home.admin.common.AdminTeal
import com.bitirmeprojesi.universitynet.ui.home.admin.common.ConfirmDialog
import com.bitirmeprojesi.universitynet.ui.home.admin.common.EntityCard
import com.bitirmeprojesi.universitynet.ui.home.admin.common.PanelTopBar
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionEmpty
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionError
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SectionLoading
import com.bitirmeprojesi.universitynet.ui.home.admin.common.SingleFieldDialog

/**
 * Fakülteler sekmesi — iki seviye: fakülte listesi ↔ seçili fakültenin bölümleri.
 * Fakülte kartına dokun → bölümler açılır (kartta "›" + "Bölümleri yönet" ipucu).
 * Ekle = etiketli buton (Fakülte ekle / Bölüm ekle). Geri (donanım/başlık) fakülteye döner.
 */
@Composable
fun YapiScreen(viewModel: YapiViewModel = hiltViewModel()) {
    // Sekmeye her girişte taze liste.
    LaunchedEffect(Unit) { viewModel.loadFaculties() }

    val faculty = viewModel.selectedFaculty
    val inDepartments = faculty != null

    var showCreate by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<Pair<String, String>?>(null) }

    BackHandler(enabled = inDepartments) { viewModel.backToFaculties() }

    Column(Modifier.fillMaxSize()) {
        if (inDepartments) {
            PanelTopBar(title = faculty!!.name, subtitle = "Bu fakültenin bölümleri", onBack = { viewModel.backToFaculties() })
        } else {
            PanelTopBar(title = "Fakülteler", subtitle = "Fakülteye dokunup bölümlerini yönet")
        }

        Box(Modifier.fillMaxSize()) {
            when {
                viewModel.isLoading -> SectionLoading()

                viewModel.errorMessage != null -> SectionError(viewModel.errorMessage!!) {
                    if (inDepartments) viewModel.openFaculty(faculty!!) else viewModel.loadFaculties()
                }

                inDepartments && viewModel.departments.isEmpty() ->
                    SectionEmpty(Icons.Outlined.Inbox, "Bu fakültede henüz bölüm yok.\nAlttaki “Bölüm ekle” butonuna dokun.")

                !inDepartments && viewModel.faculties.isEmpty() ->
                    SectionEmpty(Icons.Outlined.Inbox, "Henüz fakülte yok.\nAlttaki “Fakülte ekle” butonuna dokun.")

                else -> LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (inDepartments) {
                        items(viewModel.departments, key = { it.id }) { d ->
                            EntityCard(
                                icon = Icons.Outlined.AccountTree,
                                accent = AdminTeal,
                                title = d.name,
                                trailing = { DeleteButton { deleteTarget = d.id to d.name } },
                            )
                        }
                    } else {
                        items(viewModel.faculties, key = { it.id }) { f ->
                            EntityCard(
                                icon = Icons.Outlined.AccountBalance,
                                accent = AdminIndigo,
                                title = f.name,
                                subtitle = "Bölümleri yönet",
                                onClick = { viewModel.openFaculty(f) },
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        DeleteButton { deleteTarget = f.id to f.name }
                                        Icon(
                                            Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
            }

            ExtendedFloatingActionButton(
                onClick = { showCreate = true },
                containerColor = AdminIndigo,
                contentColor = Color.White,
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(if (inDepartments) "Bölüm ekle" else "Fakülte ekle") },
                modifier = Modifier.align(Alignment.BottomEnd).padding(20.dp),
            )
        }
    }

    if (showCreate) {
        SingleFieldDialog(
            title = if (inDepartments) "Yeni bölüm" else "Yeni fakülte",
            label = if (inDepartments) "Bölüm adı" else "Fakülte adı",
            onConfirm = { name ->
                if (inDepartments) viewModel.createDepartment(name) else viewModel.createFaculty(name)
                showCreate = false
            },
            onDismiss = { showCreate = false },
        )
    }

    deleteTarget?.let { (id, name) ->
        ConfirmDialog(
            title = "Sil",
            text = "\"$name\" silinsin mi? Bu işlem geri alınamaz.",
            onConfirm = {
                if (inDepartments) viewModel.deleteDepartment(id) else viewModel.deleteFaculty(id)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null },
        )
    }
}

@Composable
private fun DeleteButton(onClick: () -> Unit) {
    IconButton(onClick = onClick) {
        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Sil", tint = AdminCoral)
    }
}
