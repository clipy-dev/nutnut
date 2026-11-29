package dev.clipy.nutnut

import android.content.Context
import androidx.room.Room
import dev.clipy.nutnut.agent.AgentRunner
import dev.clipy.nutnut.agent.OpenAiClient
import dev.clipy.nutnut.data.SettingsStore
import dev.clipy.nutnut.data.db.NutNutDatabase
import dev.clipy.nutnut.data.provider.ProviderStore
import dev.clipy.nutnut.data.workspace.WorkspaceFs
import dev.clipy.nutnut.data.workspace.WorkspaceStore
import dev.clipy.nutnut.update.UpdateChecker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val settings = SettingsStore(context)
    val providers = ProviderStore(context)
    val workspace = WorkspaceStore(context)
    val db = Room.databaseBuilder(context, NutNutDatabase::class.java, "nutnut.db").build()
    val http: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(false)
        .build()
    val client = OpenAiClient(http)
    val files = WorkspaceFs(context, workspace)
    val agent = AgentRunner(
        appContext = context.applicationContext,
        dao = db.chat(),
        providers = providers,
        files = files,
        client = client,
    )
    val updates = UpdateChecker(http)
    val openSession = MutableStateFlow<String?>(null)
}
