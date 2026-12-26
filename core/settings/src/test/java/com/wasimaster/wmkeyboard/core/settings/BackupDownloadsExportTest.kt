package com.wasimaster.wmkeyboard.core.settings

import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackupDownloadsExportTest {

    @Test
    fun `isSealed requires encrypt flag, passphrase and salt`() {
        assertFalse(BackupDownloadsExport.isSealed(AutoBackupSettings()))
        assertFalse(BackupDownloadsExport.isSealed(AutoBackupSettings(encrypt = true, passphrase = "secret")))
        assertFalse(BackupDownloadsExport.isSealed(AutoBackupSettings(encrypt = true, kdfSalt = "c2FsdA==")))
        assertFalse(BackupDownloadsExport.isSealed(AutoBackupSettings(encrypt = false, passphrase = "secret", kdfSalt = "c2FsdA==")))
        assertTrue(BackupDownloadsExport.isSealed(AutoBackupSettings(encrypt = true, passphrase = "secret", kdfSalt = "c2FsdA==")))
    }

    @Test
    fun `fileName and mimeType reflect plain vs sealed export`() {
        val plain = BackupDownloadsExport.fileName(0L, sealed = false)
        val sealed = BackupDownloadsExport.fileName(0L, sealed = true)
        assertTrue(plain.startsWith("wmkeyboard-backup-"))
        assertTrue(plain.endsWith(".${ConfigBackup.FILE_EXTENSION}"))
        assertTrue(sealed.startsWith("wmkeyboard-backup-"))
        assertTrue(sealed.endsWith(".${ConfigBackup.ENCRYPTED_FILE_EXTENSION}"))
        assertEquals(ConfigBackup.MIME_TYPE, BackupDownloadsExport.mimeType(sealed = false))
        assertEquals(ConfigBackup.ENCRYPTED_MIME_TYPE, BackupDownloadsExport.mimeType(sealed = true))
    }

    @Test
    fun `uniqueFile appends counter when target already exists`() {
        val dir = Files.createTempDirectory("wmkb-export-test").toFile()
        try {
            val first = BackupDownloadsExport.uniqueFile(dir, "wmkeyboard-backup.wmconfig.json")
            assertEquals("wmkeyboard-backup.wmconfig.json", first.name)
            first.writeText("{}")
            val second = BackupDownloadsExport.uniqueFile(dir, "wmkeyboard-backup.wmconfig.json")
            assertEquals("wmkeyboard-backup.wmconfig (1).json", second.name)
            second.writeText("{}")
            val third = BackupDownloadsExport.uniqueFile(dir, "wmkeyboard-backup.wmconfig.json")
            assertEquals("wmkeyboard-backup.wmconfig (2).json", third.name)
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `EXPORT_BACKUP tool metadata matches opt-in one-shot non-direct-boot tool`() {
        assertTrue(ToolbarTool.EXPORT_BACKUP in OptInOnlyTools)
        assertFalse(ToolbarTool.EXPORT_BACKUP in ActionOnlyTools)
        assertFalse(ToolbarTool.EXPORT_BACKUP in EverythingTools)
        assertFalse(isDirectBootSafeTool(ToolbarTool.EXPORT_BACKUP))
        assertFalse(toolOpensScreen(ToolbarTool.EXPORT_BACKUP))
        assertTrue(isSupportedTool(ToolbarTool.EXPORT_BACKUP))
    }
}
