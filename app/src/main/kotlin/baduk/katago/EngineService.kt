package baduk.katago

import android.app.Service
import android.content.Intent
import android.os.IBinder
import baduk.engine.GoEngine
import java.io.IOException

/** Lets Baduk use KataGo, which starts with the first move and stops when Baduk leaves. */
class EngineService : Service() {

    private val installation by lazy { Installation(this) }

    @Volatile
    private var engine: Engine? = null

    /** Which network the engine started with: there is memory for one engine only. */
    private var isDeep = false

    @Volatile
    private var isDestroyed = false

    private val binder = object : GoEngine.Stub() {

        override fun levels(): Array<String> = LEVELS.toTypedArray()

        override fun isReady(): Boolean = installation.missing().isEmpty()

        override fun run(level: String, commands: String): String = use(isDeep = false) { it.run(level, commands) }

        override fun analyze(commands: String): String = use(isDeep = false) { it.analyze(commands) }

        override fun canAnalyzeDeeply(): Boolean = installation.has(Network.STRONG)

        override fun analyzeDeeply(commands: String): String = use(isDeep = true) { it.analyze(commands) }

        // Calls arrive on several threads, but the engine takes one command at a time.
        @Synchronized
        private fun use(isDeep: Boolean, action: (Engine) -> String): String = try {
            if (isDeep != this@EngineService.isDeep) {
                engine?.close()
                engine = null
                this@EngineService.isDeep = isDeep
            }
            val engine = engine ?: installation.start(isDeep).also { engine = it }
            // Baduk may have left while the engine was starting.
            if (isDestroyed) throw IOException("The service has stopped")
            action(engine)
        } catch (e: IOException) {
            engine?.close()
            engine = null
            // One of the few exceptions that reach the other app.
            throw IllegalStateException(e.message)
        }
    }

    override fun onBind(intent: Intent): IBinder = binder

    override fun onDestroy() {
        isDestroyed = true
        engine?.close()
    }
}
