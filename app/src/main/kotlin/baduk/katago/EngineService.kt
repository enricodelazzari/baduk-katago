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

    @Volatile
    private var isDestroyed = false

    private val binder = object : GoEngine.Stub() {

        override fun levels(): Array<String> = LEVELS.toTypedArray()

        override fun isReady(): Boolean = installation.missing().isEmpty()

        // Calls arrive on several threads, but the engine takes one command at a time.
        @Synchronized
        override fun run(level: String, commands: String): String = try {
            val engine = engine ?: installation.start().also { engine = it }
            // Baduk may have left while the engine was starting.
            if (isDestroyed) throw IOException("The service has stopped")
            engine.run(level, commands)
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
