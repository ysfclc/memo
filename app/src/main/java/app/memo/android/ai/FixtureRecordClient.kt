package app.memo.android.ai

import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle

/** Bounded transport for the signature-protected fixture provider.
 * The create operation is called only by FixtureRecordCreateAdapter after the canonical
 * approval has been durably consumed; this client never creates its own approval path.
 */
internal class FixtureRecordClient(context: Context) {
    private val context = context.applicationContext
    private val resolver get() = context.contentResolver

    data class Record(val id: Long, val invocation: String, val value: String, val source: String)

    fun canRead(): Boolean = runCatching {
        val pm = context.packageManager
        val provider = pm.resolveContentProvider(AUTHORITY, 0) ?: return false
        provider.packageName == PACKAGE &&
            pm.checkSignatures(context.packageName, PACKAGE) == PackageManager.SIGNATURE_MATCH &&
            context.checkSelfPermission(READ) == PackageManager.PERMISSION_GRANTED &&
            provider.readPermission == READ
    }.getOrDefault(false)

    fun canWrite(): Boolean = canRead() && runCatching {
        val provider = context.packageManager.resolveContentProvider(AUTHORITY, 0) ?: return false
        context.checkSelfPermission(WRITE) == PackageManager.PERMISSION_GRANTED &&
            provider.writePermission == WRITE
    }.getOrDefault(false)

    fun available(): Boolean = canWrite()

    fun read(invocation: String): Record? {
        require(canRead()) { "Controlled fixture read permission or trust check failed" }
        val args = base(invocation)
        val result = resolver.call(URI, "read_record", null, args) ?: return null
        return decode(result, invocation)
    }

    /** Must only be called after exact one-use approval and durable action start. */
    fun create(invocation: String, value: String, source: String): Record {
        require(available()) { "Controlled fixture is unavailable or not trusted" }
        require(value.isNotBlank() && value.length <= 4096 && '\u0000' !in value)
        require(source.isNotBlank() && source.length <= 2048 && '\u0000' !in source)
        val args = base(invocation).apply {
            putString("value", value)
            putString("source", source)
        }
        val result = resolver.call(URI, "create_record", null, args)
            ?: error("Fixture returned no write result; outcome requires review")
        return decode(result, invocation).also {
            check(it.value == value && it.source == source) { "Fixture write result differs; outcome requires review" }
        }
    }

    private fun base(invocation: String): Bundle {
        require(invocation.isNotBlank() && invocation.length <= 200 && '\u0000' !in invocation)
        return Bundle().apply {
            putInt("version", VERSION)
            putString("invocation", invocation)
        }
    }

    private fun decode(result: Bundle, invocation: String): Record {
        check(result.getInt("version", -1) == VERSION) { "Unsupported fixture contract" }
        val id = result.getLong("id", -1)
        val key = result.getString("invocation") ?: error("Missing fixture invocation")
        val value = result.getString("value") ?: error("Missing fixture value")
        val source = result.getString("source") ?: error("Missing fixture source")
        check(id > 0 && key == invocation && value.length <= 4096 && source.length <= 2048)
        return Record(id, key, value, source)
    }

    companion object {
        const val PACKAGE = "app.memo.fixture"
        const val AUTHORITY = "app.memo.fixture.records"
        const val READ = "app.memo.fixture.permission.READ_RECORD"
        const val WRITE = "app.memo.fixture.permission.WRITE_RECORD"
        const val VERSION = 1
        val URI: Uri = Uri.parse("content://$AUTHORITY")
    }
}
