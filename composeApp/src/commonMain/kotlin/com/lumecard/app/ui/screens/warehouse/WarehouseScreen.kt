package com.lumecard.app.ui.screens.warehouse

import com.lumecard.app.di.rememberInjectedScreenModel

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.lumecard.app.i18n.I18nManager
import com.lumecard.app.ui.components.EmojiPickerField
import com.lumecard.app.ui.components.LumeCardDialog
import com.lumecard.app.ui.components.LumeCardTextField
import com.lumecard.app.ui.components.LumeCardTopBar
import com.lumecard.app.ui.screens.card.CreateCardScreen
import com.lumecard.app.ui.screens.dashboard.DashboardScreen
import com.lumecard.app.ui.theme.LumeCardTheme
import com.lumecard.shared.model.Card
import com.lumecard.shared.model.CardType
import kotlinx.coroutines.launch
import org.koin.compose.koinInject

class WarehouseScreen : Screen {
    override val key: ScreenKey = "Warehouse"

    @OptIn(ExperimentalMaterial3Api::class)
    @Suppress("OverloadResolutionAmbiguity")
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val viewModel: WarehouseViewModel = rememberInjectedScreenModel()
        val strings = koinInject<I18nManager>().strings
        val spacing = LumeCardTheme.spacing
        val radius = LumeCardTheme.radius
        val treeNodes by viewModel.treeNodes.collectAsState()
        val isLoading by viewModel.isLoading.collectAsState()
        val selectedIds by viewModel.selectedIds.collectAsState()
        val searchQuery by viewModel.searchQuery.collectAsState()
        val scope = rememberCoroutineScope()

        var showCreateDialog by remember { mutableStateOf(false) }
        var createType by remember { mutableStateOf(NodeType.KNOWLEDGE_BASE) }
        var createParentId by remember { mutableStateOf<String?>(null) }
        var dialogName by remember { mutableStateOf("") }
        var dialogDesc by remember { mutableStateOf("") }
        var dialogTitle by remember { mutableStateOf("") }
        var editingNode by remember { mutableStateOf<TreeNode?>(null) }
        var showDeleteConfirm by remember { mutableStateOf(false) }
        var deleteTargetId by remember { mutableStateOf<String?>(null) }

        val isSelectMode = selectedIds.isNotEmpty()

        Scaffold(
            topBar = {
                if (isSelectMode) {
                    TopAppBar(
                        title = { Text(strings.warehouseSelectedCount(selectedIds.size)) },
                        navigationIcon = {
                            IconButton(onClick = { viewModel.clearSelection() }) {
                                Icon(Icons.Default.Close, contentDescription = strings.actionCancel)
                            }
                        },
                        actions = {
                            IconButton(onClick = { viewModel.selectAll() }) {
                                Icon(Icons.Default.Check, contentDescription = strings.actionSelectAll)
                            }
                            IconButton(onClick = { showDeleteConfirm = true }) {
                                Icon(Icons.Default.Delete, contentDescription = strings.actionDelete, tint = MaterialTheme.colorScheme.error)
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    )
                } else {
                    LumeCardTopBar(
                        title = strings.warehouseTitle,
                        onBack = { navigator.replace(DashboardScreen()) },
                        action = {
                            IconButton(onClick = {
                                createType = NodeType.KNOWLEDGE_BASE
                                createParentId = null
                                dialogName = ""
                                dialogDesc = ""
                                showCreateDialog = true
                            }) {
                                Icon(Icons.Default.Add, contentDescription = strings.warehouseAdd)
                            }
                        }
                    )
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding),
            ) {
                // Search bar
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { viewModel.setSearchQuery(it) },
                    placeholder = { Text(strings.warehouseSearch) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { viewModel.setSearchQuery("") }) {
                                Icon(Icons.Default.Clear, contentDescription = null)
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.md, vertical = spacing.sm),
                )

                if (isLoading) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (treeNodes.isEmpty()) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.AutoMirrored.Filled.List, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f))
                            Spacer(Modifier.height(spacing.md))
                            Text(strings.warehouseEmpty, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.height(spacing.sm))
                            FilledTonalButton(onClick = {
                                createType = NodeType.KNOWLEDGE_BASE
                                createParentId = null
                                dialogName = ""
                                dialogDesc = ""
                                showCreateDialog = true
                            }) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(spacing.sm))
                                Text(strings.warehouseCreateKB)
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.md),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        TextButton(
                            onClick = { viewModel.expandAll() },
                            interactionSource = null,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text(strings.warehouseExpandAll, style = MaterialTheme.typography.labelMedium)
                        }
                        TextButton(
                            onClick = { viewModel.collapseAll() },
                            interactionSource = null,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        ) {
                            Text(strings.warehouseCollapseAll, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = spacing.md, vertical = spacing.sm),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(treeNodes, key = { it.id }) { node ->
                            TreeNodeItem(
                                node = node,
                                isSelected = node.id in selectedIds,
                                isSelectMode = isSelectMode,
                                onToggleExpand = { viewModel.toggleExpand(node.id) },
                                onToggleSelect = { viewModel.toggleSelect(node.id) },
                                onAddDeck = {
                                    createType = NodeType.DECK
                                    createParentId = node.id
                                    dialogName = ""
                                    dialogDesc = ""
                                    showCreateDialog = true
                                },
                                onEdit = {
                                    editingNode = node
                                    dialogName = node.name
                                    dialogDesc = ""
                                    showCreateDialog = true
                                },
                                onDelete = {
                                    deleteTargetId = node.id
                                    showDeleteConfirm = true
                                },
                                onAddCard = null,
                                onEditCard = null,
                                onDeleteCard = null,
                                spacing = spacing,
                                radius = radius,
                            )
                            AnimatedVisibility(
                                visible = node.isExpanded,
                                enter = expandVertically(),
                                exit = shrinkVertically(),
                            ) {
                                Column(modifier = Modifier.padding(start = 16.dp)) {
                                    node.children.forEach { child ->
                                        TreeNodeItem(
                                            node = child,
                                            isSelected = child.id in selectedIds,
                                            isSelectMode = isSelectMode,
                                            onToggleExpand = { viewModel.toggleExpand(child.id) },
                                            onToggleSelect = { viewModel.toggleSelect(child.id) },
                                            onAddDeck = null,
                                            onEdit = {
                                                editingNode = child
                                                dialogName = child.name
                                                dialogDesc = ""
                                                showCreateDialog = true
                                            },
                                            onDelete = {
                                                deleteTargetId = child.id
                                                showDeleteConfirm = true
                                            },
                                            onAddCard = if (child.type == NodeType.DECK) {
                                                {
                                                    createType = NodeType.CARD
                                                    createParentId = child.id
                                                    dialogName = ""
                                                    dialogDesc = ""
                                                    dialogTitle = ""
                                                    showCreateDialog = true
                                                }
                                            } else null,
                                            onEditCard = if (child.type == NodeType.CARD) {
                                                {
                                                    val cardObj = child.data as? Card
                                                    editingNode = child
                                                    dialogName = cardObj?.front ?: child.name
                                                    dialogDesc = cardObj?.back ?: ""
                                                    dialogTitle = cardObj?.title ?: ""
                                                    showCreateDialog = true
                                                }
                                            } else null,
                                            onDeleteCard = if (child.type == NodeType.CARD) {
                                                {
                                                    deleteTargetId = child.id
                                                    showDeleteConfirm = true
                                                }
                                            } else null,
                                            spacing = spacing,
                                            radius = radius,
                                        )
                                        AnimatedVisibility(
                                            visible = child.isExpanded && child.type == NodeType.DECK,
                                            enter = expandVertically(),
                                            exit = shrinkVertically(),
                                        ) {
                                            Column(modifier = Modifier.padding(start = 16.dp)) {
                                                child.children.forEach { card ->
                                                    val cardObj = card.data as? Card
                                                    val openCardEditor: (() -> Unit)? = cardObj?.let {
                                                        {
                                                            navigator.push(
                                                                CreateCardScreen(child.id, child.name, editCardId = it.id, onCardSaved = viewModel::loadData)
                                                            )
                                                        }
                                                    }
                                                    TreeNodeItem(
                                                        node = card,
                                                        isSelected = card.id in selectedIds,
                                                        isSelectMode = isSelectMode,
                                                        onToggleExpand = {},
                                                        onToggleSelect = { viewModel.toggleSelect(card.id) },
                                                        onAddDeck = null,
                                                        onEdit = {
                                                            if (cardObj?.type == CardType.TRUE_FALSE && openCardEditor != null) {
                                                                openCardEditor()
                                                            } else {
                                                                editingNode = card
                                                                dialogName = cardObj?.front ?: card.name
                                                                dialogDesc = cardObj?.back ?: ""
                                                                dialogTitle = cardObj?.title ?: ""
                                                                showCreateDialog = true
                                                            }
                                                        },
                                                        onDelete = {
                                                            deleteTargetId = card.id
                                                            showDeleteConfirm = true
                                                        },
                                                        onAddCard = null,
                                                        onEditCard = openCardEditor,
                                                        onDeleteCard = null,
                                                        spacing = spacing,
                                                        radius = radius,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Create dialog
        if (showCreateDialog) {
            val title = when {
                editingNode != null -> strings.warehouseEdit
                createType == NodeType.KNOWLEDGE_BASE -> strings.warehouseCreateKB
                createType == NodeType.DECK -> strings.warehouseCreateDeck
                createType == NodeType.CARD -> strings.warehouseCreateCard
                else -> strings.warehouseAdd
            }
            val defaultIcon = when {
                editingNode?.type == NodeType.KNOWLEDGE_BASE -> (editingNode?.data as? com.lumecard.shared.model.KnowledgeBase)?.icon ?: com.lumecard.shared.model.KnowledgeBase.emojis.first()
                editingNode?.type == NodeType.DECK -> (editingNode?.data as? com.lumecard.shared.model.Deck)?.icon ?: com.lumecard.shared.model.Deck.icons.first()
                createType == NodeType.KNOWLEDGE_BASE -> com.lumecard.shared.model.KnowledgeBase.emojis.first()
                createType == NodeType.DECK -> com.lumecard.shared.model.Deck.icons.first()
                else -> "\uD83D\uDCC1"
            }
            var dialogIcon by remember { mutableStateOf(defaultIcon) }
            LumeCardDialog(
                title = title,
                onDismiss = { showCreateDialog = false; editingNode = null; dialogTitle = "" },
                onConfirm = {
                    scope.launch {
                        if (editingNode != null) {
                            when (editingNode!!.type) {
                                NodeType.KNOWLEDGE_BASE -> viewModel.updateKnowledgeBase(editingNode!!.id, dialogName, dialogDesc.ifBlank { null }, dialogIcon)
                                NodeType.DECK -> viewModel.updateDeck(editingNode!!.id, dialogName, dialogDesc.ifBlank { null }, dialogIcon)
                                NodeType.CARD -> viewModel.updateCard(editingNode!!.id, dialogName, dialogDesc, dialogTitle)
                            }
                        } else {
                            when (createType) {
                                NodeType.KNOWLEDGE_BASE -> viewModel.createKnowledgeBase(dialogName, dialogDesc.ifBlank { null }, dialogIcon)
                                NodeType.DECK -> viewModel.createDeck(createParentId!!, dialogName, dialogDesc.ifBlank { null }, dialogIcon)
                                NodeType.CARD -> viewModel.createCard(createParentId!!, dialogName, dialogDesc, title = dialogTitle)
                            }
                        }
                        showCreateDialog = false
                        editingNode = null
                    }
                },
                confirmText = strings.actionSave,
                confirmEnabled = dialogName.isNotBlank(),
            ) {
                if (createType == NodeType.CARD || editingNode?.type == NodeType.CARD) {
                    LumeCardTextField(value = dialogTitle, onValueChange = { dialogTitle = it }, label = strings.cardTitle)
                }
                LumeCardTextField(value = dialogName, onValueChange = { dialogName = it }, label = strings.fieldName)
                if (createType != NodeType.CARD && editingNode?.type != NodeType.CARD) {
                    EmojiPickerField(
                        icon = dialogIcon,
                        onIconChange = { dialogIcon = it },
                        label = strings.emojiChoose,
                    )
                }
                LumeCardTextField(
                    value = dialogDesc,
                    onValueChange = { dialogDesc = it },
                    label = if (createType == NodeType.CARD || editingNode?.type == NodeType.CARD) strings.warehouseCardContent else strings.fieldDescription,
                    singleLine = false,
                )
            }
        }

        // Delete confirm
        if (showDeleteConfirm) {
            LumeCardDialog(
                title = strings.warehouseDeleteConfirm,
                onDismiss = { showDeleteConfirm = false; deleteTargetId = null },
                onConfirm = {
                    scope.launch {
                        if (isSelectMode) {
                            viewModel.batchDelete()
                        } else if (deleteTargetId != null) {
                            val id = deleteTargetId!!
                            val node = treeNodes.flatMap { listOf(it) + it.children + it.children.flatMap { c -> c.children } }.find { it.id == id }
                            when (node?.type) {
                                NodeType.KNOWLEDGE_BASE -> viewModel.deleteKnowledgeBase(id)
                                NodeType.DECK -> viewModel.deleteDeck(id)
                                NodeType.CARD -> viewModel.deleteCard(id)
                                else -> {}
                            }
                        }
                        showDeleteConfirm = false
                        deleteTargetId = null
                    }
                },
                confirmText = strings.actionConfirm,
            ) {
                Text(strings.warehouseDeleteDesc, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Suppress("OverloadResolutionAmbiguity")
@Composable
private fun TreeNodeItem(
    node: TreeNode,
    isSelected: Boolean,
    isSelectMode: Boolean,
    onToggleExpand: () -> Unit,
    onToggleSelect: () -> Unit,
    onAddDeck: (() -> Unit)?,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onAddCard: (() -> Unit)?,
    onEditCard: (() -> Unit)?,
    onDeleteCard: (() -> Unit)?,
    spacing: com.lumecard.app.ui.theme.LumeCardSpacing,
    radius: com.lumecard.app.ui.theme.LumeCardRadius,
) {
    val strings = koinInject<I18nManager>().strings
    val entityEmoji = when (node.type) {
        NodeType.KNOWLEDGE_BASE -> (node.data as? com.lumecard.shared.model.KnowledgeBase)?.icon
        NodeType.DECK -> (node.data as? com.lumecard.shared.model.Deck)?.icon
        NodeType.CARD -> null
    }
    val icon = when (node.type) {
        NodeType.KNOWLEDGE_BASE -> Icons.Default.Star
        NodeType.DECK -> Icons.AutoMirrored.Filled.List
        NodeType.CARD -> Icons.Default.Create
    }
    val iconTint = when (node.type) {
        NodeType.KNOWLEDGE_BASE -> MaterialTheme.colorScheme.primary
        NodeType.DECK -> MaterialTheme.colorScheme.tertiary
        NodeType.CARD -> MaterialTheme.colorScheme.secondary
    }
    val childCount = node.children.size

    val cardModifier = Modifier.fillMaxWidth().let { modifier ->
        if (node.type == NodeType.CARD && onEditCard != null) {
            modifier.clickable { onEditCard() }
        } else if (node.type != NodeType.CARD && childCount > 0 && !isSelectMode) {
            modifier.clickable { onToggleExpand() }
        } else {
            modifier
        }
    }

    Card(
        modifier = cardModifier,
        shape = radius.card,
        colors = CardDefaults.cardColors(
            containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
        ),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.sm, vertical = spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (isSelectMode) {
                Checkbox(
                    checked = isSelected,
                    onCheckedChange = { onToggleSelect() },
                    interactionSource = null,
                )
            }

            if (node.type != NodeType.CARD && childCount > 0) {
                IconButton(onClick = onToggleExpand, modifier = Modifier.size(32.dp)) {
                    Icon(
                        if (node.isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                }
            } else {
                Spacer(Modifier.width(32.dp))
            }

            if (!entityEmoji.isNullOrBlank()) {
                Text(entityEmoji, style = MaterialTheme.typography.titleLarge)
            } else {
                Icon(icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(spacing.sm))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    node.name,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (childCount > 0) {
                    Text(
                        strings.warehouseChildCount(childCount),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (!isSelectMode) {
                if (onAddDeck != null) {
                    IconButton(onClick = onAddDeck, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Add, contentDescription = strings.warehouseAdd, modifier = Modifier.size(16.dp))
                    }
                }
                if (onAddCard != null) {
                    IconButton(onClick = onAddCard, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Add, contentDescription = strings.cardAdd, modifier = Modifier.size(16.dp))
                    }
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = strings.warehouseEdit, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = strings.actionDelete, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
