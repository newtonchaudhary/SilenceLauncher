package dev.silence.launcher

import android.app.backup.BackupAgentHelper
import android.app.backup.BackupDataInput
import android.app.backup.BackupDataOutput
import android.app.backup.FileBackupHelper
import android.os.ParcelFileDescriptor

class PagerBackupAgent : BackupAgentHelper() {

    override fun onCreate() {
        super.onCreate()
        val prefsHelper = FileBackupHelper(this, "datastore/silence_launcher_prefs.preferences_pb")
        addHelper("silence_prefs", prefsHelper)
    }

    override fun onBackup(
        oldState: ParcelFileDescriptor?,
        data: BackupDataOutput?,
        newState: ParcelFileDescriptor?
    ) {
        super.onBackup(oldState, data, newState)
    }

    override fun onRestore(
        data: BackupDataInput?,
        appVersionCode: Int,
        newState: ParcelFileDescriptor?
    ) {
        super.onRestore(data, appVersionCode, newState)
    }
}
