package com.promptblock.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.*
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONObject
import java.util.UUID

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { PromptBlock(intent?.data) } }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun PromptBlock(initialUri: Uri?) {
    val ctx = LocalContext.current
    val hasFirebase = remember { FirebaseApp.getApps(ctx).isNotEmpty() }
    val auth = remember { if (hasFirebase) FirebaseAuth.getInstance() else null }
    var user by remember { mutableStateOf(auth?.currentUser) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var visitor by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(listOf<Pair<String,String>>()) }
    var tab by remember { mutableIntStateOf(0) }
    val domain = "https://${ctx.getString(R.string.public_web_domain)}"
    fun copy(text: String, confirmation: String = "Copied") { (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("PromptBlock", text)); message = confirmation }
    fun loadUri(uri: Uri?) {
        if (uri == null) return
        uri.getQueryParameter("d")?.let { encoded -> try { val json = JSONObject(String(Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING))); title = json.optString("title"); body = json.optString("content"); visitor = true } catch (_: Exception) { message = "This prompt link is invalid." } }
        val id = uri.getQueryParameter("p") ?: uri.pathSegments.takeIf { it.size >= 2 && it[0] == "p" }?.get(1)
        if (id != null && hasFirebase) { visitor = true; FirebaseFirestore.getInstance().collection("prompts").document(id).get().addOnSuccessListener { d -> if (d.exists()) { title = d.getString("title") ?: ""; body = d.getString("content") ?: "" } else message = "Prompt not found." }.addOnFailureListener { message = "Could not load prompt: ${it.localizedMessage}" } }
        else if (id != null) message = "Connect Firebase to resolve short links."
    }
    LaunchedEffect(initialUri) { loadUri(initialUri) }
    LaunchedEffect(user?.uid) { user?.let { u -> if (u.isEmailVerified) FirebaseFirestore.getInstance().collection("prompts").whereEqualTo("ownerId", u.uid).get().addOnSuccessListener { q -> saved = q.documents.map { it.id to (it.getString("title") ?: "Untitled") } } } }
    MaterialTheme {
        Scaffold(topBar = { TopAppBar(title = { Text(if (visitor) "One-Copy Prompt" else "PromptBlock") }, actions = { if (user != null) TextButton(onClick = { auth?.signOut(); user = null }) { Text("Sign out") } }) }) { padding ->
            Column(Modifier.padding(padding).padding(18.dp).fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!visitor) {
                    OutlinedTextField(title, { if (it.length <= 120) title = it }, label = { Text("Prompt title (optional)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                    OutlinedTextField(body, { if (it.length <= 20000) { body = it; link = "" } }, label = { Text("Prompt body") }, modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp), supportingText = { Text("${body.length}/20000 characters") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = { val clip = (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).primaryClip; if (clip != null) body = clip.getItemAt(0).coerceToText(ctx).toString().take(20000) }) { Text("Paste from Clipboard") }; OutlinedButton(onClick = { title = ""; body = ""; link = ""; message = "" }) { Text("Clear") } }
                }
                if (body.isNotEmpty()) {
                    ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("ONE-COPY BLOCK", style = MaterialTheme.typography.labelLarge); if (title.isNotBlank()) Text(title, style = MaterialTheme.typography.titleLarge); Text("${body.trim().split(Regex("\\s+")).size} words  ·  ${body.length} characters  ·  ${body.lines().size} lines"); Button(onClick = { copy(body) }, modifier = Modifier.fillMaxWidth()) { Text(if (message == "Copied") "Copied ✓" else "Copy Prompt") } } }
                    if (!visitor) ElevatedCard(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("SHAREABLE LINK", style = MaterialTheme.typography.labelLarge)
                        Button(onClick = {
                            if (user != null && user!!.isEmailVerified && hasFirebase) {
                                val db = FirebaseFirestore.getInstance(); val id = UUID.randomUUID().toString().replace("-", "").take(7)
                                val data = mapOf("title" to title.ifBlank { "Prompt" }, "content" to body, "ownerId" to user!!.uid, "charCount" to body.length, "wordCount" to body.trim().split(Regex("\\s+")).size, "createdAt" to FieldValue.serverTimestamp(), "updatedAt" to FieldValue.serverTimestamp())
                                db.collection("prompts").document(id).set(data).addOnSuccessListener { link = "$domain/?p=$id"; message = "Link ready"; saved = saved + (id to title.ifBlank { "Prompt" }) }.addOnFailureListener { message = "Save failed: ${it.localizedMessage}" }
                            } else { val json = JSONObject().put("title", title).put("content", body).toString(); val data = Base64.encodeToString(json.toByteArray(), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING); link = "$domain/?d=$data" }
                        }, modifier = Modifier.fillMaxWidth()) { Text(if (user == null) "Create instant link" else "Save and create short link") }
                        if (link.isNotBlank()) { SelectionContainer { Text(link) }; OutlinedButton(onClick = { copy(link, "Link copied") }, modifier = Modifier.fillMaxWidth()) { Text("Copy Link") } }
                        TabRow(selectedTabIndex = tab) { listOf("YouTube Description", "YouTube Comment", "Instagram Comment").forEachIndexed { i, label -> Tab(i == tab, { tab = i }, text = { Text(label, maxLines = 1) }) } }
                        val social = when (tab) { 0 -> "Check out this prompt${title.takeIf { it.isNotBlank() }?.let { ": $it" } ?: ""}:\n$link"; 1 -> "Prompt${title.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""}: $link"; else -> "Save this prompt: $link" }
                        if (link.isNotBlank()) OutlinedButton(onClick = { copy(social, "Post text copied") }, modifier = Modifier.fillMaxWidth()) { Text("Copy for Post") }
                    } }
                }
                if (user == null && !visitor) Button(onClick = {
                    if (!hasFirebase) { message = "Add google-services.json and configure Firebase first."; return@Button }
                    val clientIdId = ctx.resources.getIdentifier("default_web_client_id", "string", ctx.packageName)
                    if (clientIdId == 0) { message = "Add Firebase web client configuration first."; return@Button }
                    val option = GetGoogleIdOption.Builder().setFilterByAuthorizedAccounts(false).setServerClientId(ctx.getString(clientIdId)).setAutoSelectEnabled(false).build()
                    val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                    CredentialManager.create(ctx).getCredentialAsync(ctx, request, null, ctx.mainExecutor, object : CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                        override fun onResult(result: GetCredentialResponse) { try { val token = GoogleIdTokenCredential.createFrom(result.credential.data).idToken; FirebaseAuth.getInstance().signInWithCredential(GoogleAuthProvider.getCredential(token, null)).addOnSuccessListener { user = it.user } } catch (e: Exception) { message = e.localizedMessage ?: "Sign-in failed" } }
                        override fun onError(e: GetCredentialException) { message = e.localizedMessage ?: "Google sign-in failed" }
                    })
                }) { Text("Continue with Google") }
                if (user != null && !user!!.isEmailVerified) Text("Verify your email to save and list prompts.")
                if (user != null && !visitor) { Text("Saved Links", style = MaterialTheme.typography.titleLarge); saved.forEach { (id, label) -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { TextButton(onClick = { link = "$domain/?p=$id"; FirebaseFirestore.getInstance().collection("prompts").document(id).get().addOnSuccessListener { d -> title = d.getString("title") ?: ""; body = d.getString("content") ?: ""; visitor = true } }) { Text("Preview · $label") }; TextButton(onClick = { copy("$domain/?p=$id", "Link copied") }) { Text("Copy") }; TextButton(onClick = { FirebaseFirestore.getInstance().collection("prompts").document(id).delete().addOnSuccessListener { saved = saved.filterNot { it.first == id } } }) { Text("Delete") } } } }
                if (visitor) OutlinedButton(onClick = { visitor = false; title = ""; body = ""; message = "" }) { Text("Create a new prompt link") }
                if (message.isNotBlank()) Text(message, color = MaterialTheme.colorScheme.primary)
                if (!hasFirebase) Text("Firebase is not configured yet. Instant encoded sharing works without sign-in.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
