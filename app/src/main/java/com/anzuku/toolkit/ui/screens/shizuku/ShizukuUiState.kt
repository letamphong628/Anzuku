package com.anzuku.toolkit.ui.screens.shizuku

import com.anzuku.toolkit.domain.model.CommandResult
import com.anzuku.toolkit.domain.model.ExecutionBackend
import com.anzuku.toolkit.domain.model.RootInfo
import com.anzuku.toolkit.domain.model.ShizukuInfo

data class ShizukuUiState(
    val shizukuInfo: ShizukuInfo = ShizukuInfo(),
    val rootInfo: RootInfo = RootInfo(),
    val activeBackend: ExecutionBackend = ExecutionBackend.NORMAL,
    val isRefreshing: Boolean = false,
    val isTestingCommand: Boolean = false,
    val lastTestResult: CommandResult? = null
)
