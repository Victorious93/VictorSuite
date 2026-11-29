package com.termux.victor.companions

import androidx.core.content.FileProvider

/** Uses only companion_apk_paths.xml; never exposes arbitrary app-private files. */
class CompanionApkFileProvider : FileProvider()
