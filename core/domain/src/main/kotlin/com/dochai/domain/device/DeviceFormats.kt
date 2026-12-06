package com.dochai.domain.device

import com.dochai.domain.model.EngineEnvironment

/** The device's 12/24-hour and date-order preferences, folded into what the engine needs for a turn. */
interface DeviceFormats {
    fun environment(historySaved: Boolean): EngineEnvironment
}
