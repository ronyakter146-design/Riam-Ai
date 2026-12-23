package com.riam.ai

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import java.text.DateFormat
import java.util.Date

private val Bg = Color(0xFF060A26)
private val Panel = Color(0xFF191C45)
private val Edge = Color(0xFF45478A)
private val Purple = Brush.verticalGradient(listOf(Color(0xFF7D20FF), Color(0xFF5B0CF5)))
private val Blue = Brush.verticalGradient(listOf(Color(0xFF1479FF), Color(0xFF0964E8)))
private val Grey = Brush.verticalGradient(listOf(Color(0xFF45456F), Color(0xFF3D3D66)))
private val Green = Color(0xFF1EDB6B)

@Composable private fun Page(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF11143D), Bg, Bg))).safeDrawingPadding(), content = content)

@Composable private fun TopBar(title: String, icon: ImageVector, onIcon: () -> Unit, end: @Composable () -> Unit = { Spacer(Modifier.width(48.dp)) }) =
    Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onIcon) { Icon(icon, "Navigate", tint = Color.White, modifier = Modifier.size(32.dp)) }
        Text(title, Modifier.weight(1f), Color.White, 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1)
        end()
    }

@Composable private fun BigButton(label: String, icon: ImageVector, brush: Brush, enabled: Boolean = true, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(Modifier.fillMaxWidth().alpha(if (enabled) 1f else .5f).shadow(10.dp, shape, spotColor = Color(0xFF7D20FF))
        .clip(shape).background(brush).clickable(enabled, onClick = onClick).heightIn(min = 60.dp),
        Arrangement.Center, Alignment.CenterVertically) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(30.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable fun HomeScreen(vm: ChatViewModel, go: (String) -> Unit) = Page {
    TopBar("Riam AI", Icons.Default.Menu, { go("model") })
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
        Image(painterResource(R.drawable.hero), null, Modifier.fillMaxWidth().aspectRatio(514f / 195f), contentScale = ContentScale.Fit)
        Row(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(16.dp)).border(1.dp, Edge, RoundedCornerShape(16.dp)).padding(18.dp),
            Arrangement.Center, Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).background(Green, CircleShape), Alignment.Center) { Icon(Icons.Default.Check, null, tint = Bg) }
            Spacer(Modifier.width(16.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (vm.loaded) "Model Loaded" else "Model Not Loaded", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(vm.error ?: vm.busy ?: if (vm.loaded) "Ready to chat" else "Load your own GGUF model", color = Color.White, fontSize = 14.sp, textAlign = TextAlign.Center)
            }
        }
        BigButton("Load Model", Icons.Default.FolderOpen, Purple) { go("model") }
        BigButton("Start Chat", Icons.Default.Sms, Blue) { go("chat") }
        Row(Modifier.padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Memory, null, tint = Color.White)
            Text("  Local GGUF chat on device", color = Color.White, fontSize = 14.sp)
        }
    }
}

@Composable fun ModelScreen(vm: ChatViewModel, go: (String) -> Unit) = Page {
    val picker = rememberLauncherForActivityResult(OpenDocument()) { it?.let(vm::choose) }
    val idle = vm.busy == null && !vm.generating
    TopBar("Select Model", Icons.AutoMirrored.Filled.ArrowBack, { go("home") })
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp), Arrangement.spacedBy(14.dp)) {
        Column(Modifier.fillMaxWidth().heightIn(min = 240.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF11153A))
            .drawBehind { drawRoundRect(Color(0xFF6D63C8), cornerRadius = CornerRadius(20.dp.toPx()),
                style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(18f, 12f)))) }
            .clickable(idle) { picker.launch(arrayOf("*/*")) }.padding(20.dp),
            Arrangement.Center, Alignment.CenterHorizontally) {
            if (vm.busy != null) CircularProgressIndicator(Modifier.size(72.dp))
            else Icon(Icons.Default.CreateNewFolder, null, Modifier.size(90.dp), Color(0xFFB0A8FF))
            Text("Choose .gguf file", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Select your GGUF model\nfrom device storage", color = Color.White, textAlign = TextAlign.Center)
        }
        BigButton("Load Model", Icons.Default.Download, Purple, idle && !vm.loaded && vm.modelPath != null, vm::load)
        BigButton("Unload Model", Icons.Default.Delete, Grey, idle && vm.loaded, vm::unload)
        Row(Modifier.fillMaxWidth().border(1.dp, Edge, RoundedCornerShape(12.dp)).padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, null, tint = Color(0xFF8C8CFF))
            Text("  " + vm.status, color = Color.White, fontSize = 14.sp)
        }
    }
}

@Composable fun ChatScreen(vm: ChatViewModel, go: (String) -> Unit) = Page {
    var draft by rememberSaveable { mutableStateOf("") }
    val list = rememberLazyListState()
    LaunchedEffect(vm.messages.size, vm.messages.lastOrNull()?.text) {
        val nearEnd = (list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0) >= vm.messages.size - 3
        if (vm.messages.isNotEmpty() && !list.isScrollInProgress && (nearEnd || vm.messages.last().text.isEmpty())) list.scrollToItem(vm.messages.size - 1, Int.MAX_VALUE / 2)
    }
    TopBar("Riam AI Chat", Icons.AutoMirrored.Filled.ArrowBack, { go("home") }) {
        val tint = if (vm.loaded) Green else Color(0xFFFFB74D)
        Row(Modifier.border(1.dp, tint.copy(.5f), CircleShape).background(tint.copy(.15f), CircleShape).clickable { go("model") }.padding(8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(if (vm.loaded) Icons.Default.CheckCircle else Icons.Default.Info, null, Modifier.size(16.dp), tint)
            Text(if (vm.loaded) " Model Loaded" else " Not Loaded", color = tint, fontSize = 12.sp)
        }
    }
    Box(Modifier.weight(1f).fillMaxWidth()) {
        if (vm.messages.isEmpty()) Text(if (vm.loaded) "Say hello to start chatting" else "Load a model to start chatting",
            Modifier.align(Alignment.Center), Color.Gray)
        LazyColumn(Modifier.fillMaxSize(), list, PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(vm.messages, key = { it.id }) { Bubble(it) }
        }
    }
    vm.error?.let { Text(it, Modifier.padding(horizontal = 16.dp), Color(0xFFFF8A80), 13.sp) }
    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(draft, { draft = it }, Modifier.weight(1f), placeholder = { Text("Type a message...") },
            shape = RoundedCornerShape(24.dp), maxLines = 4,
            colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Panel, focusedContainerColor = Panel,
                unfocusedBorderColor = Edge, focusedTextColor = Color.White, unfocusedTextColor = Color.White))
        Spacer(Modifier.width(8.dp))
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).background(Purple)
            .alpha(if (vm.loaded) 1f else .5f)
            .clickable(vm.loaded) { if (vm.generating) vm.stopReply() else if (vm.send(draft)) draft = "" }, Alignment.Center) {
            Icon(if (vm.generating) Icons.Default.Stop else Icons.AutoMirrored.Filled.Send,
                if (vm.generating) "Stop" else "Send", tint = Color.White)
        }
    }
    Box(Modifier.padding(horizontal = 12.dp).padding(bottom = 10.dp)) { BigButton("Clear Chat", Icons.Default.Delete, SolidColor(Panel), onClick = vm::clear) }
}

@Composable private fun Bubble(m: Message) {
    val clipboard = LocalClipboardManager.current
    var copied by remember(m.text) { mutableStateOf(false) }
    val time = remember(m.id) { DateFormat.getTimeInstance(DateFormat.SHORT).format(Date(m.id)) }
    Row(Modifier.fillMaxWidth(), if (m.fromUser) Arrangement.End else Arrangement.Start) {
        if (!m.fromUser) Image(painterResource(R.drawable.bot), null, Modifier.padding(end = 10.dp).size(48.dp).clip(CircleShape))
        Column(Modifier.weight(1f, false), horizontalAlignment = if (m.fromUser) Alignment.End else Alignment.Start) {
            val box = Modifier.clip(RoundedCornerShape(20.dp, 20.dp, if (m.fromUser) 4.dp else 20.dp, if (m.fromUser) 20.dp else 4.dp)).background(if (m.fromUser) Purple else SolidColor(Panel)).padding(14.dp, 10.dp)
            Column(box) {
                if (m.text.isEmpty()) CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp, color = Color.White)
                else Text(m.text, color = Color.White, fontSize = 16.sp)
                if (!m.fromUser) Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(time, color = Color.LightGray, fontSize = 11.sp)
                    if (m.text.isNotEmpty()) TextButton({ clipboard.setText(AnnotatedString(m.text)); copied = true }) {
                        Icon(if (copied) Icons.Default.Check else Icons.Default.ContentCopy, null, Modifier.size(16.dp), Color(0xFFB0A8FF))
                        Text(if (copied) " Copied" else " Copy", color = Color(0xFFB0A8FF), fontSize = 13.sp)
                    }
                }
            }
            if (m.fromUser) Row { Text("$time ", color = Color.LightGray, fontSize = 11.sp)
                Icon(Icons.Default.DoneAll, null, Modifier.size(15.dp), Color(0xFF3EA6FF)) }
        }
        if (m.fromUser) Icon(Icons.Default.Person, null, Modifier.padding(start = 8.dp).size(36.dp), Color(0xFF5AA9FF))
    }
}
