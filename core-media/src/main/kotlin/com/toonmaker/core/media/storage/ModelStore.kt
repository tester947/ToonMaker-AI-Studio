package com.toonmaker.core.media.storage

import com.toonmaker.core.common.model.ModelInfo
import com.toonmaker.core.common.model.ModelKind
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/** Where downloaded models live and whether each one is present. */
@Singleton
class ModelStore @Inject constructor(private val storage: StorageLayout) {
    fun fileFor(model: ModelInfo): File = File(
        if (model.kind == ModelKind.LANGUAGE) storage.languageModels else storage.speechModels,
        model.fileName,
    )

    fun isInstalled(model: ModelInfo): Boolean = fileFor(model).let { it.isFile && it.length() > 0 }

    fun delete(model: ModelInfo): Boolean = fileFor(model).delete()
}
