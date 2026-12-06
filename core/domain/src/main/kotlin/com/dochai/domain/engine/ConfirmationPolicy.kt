package com.dochai.domain.engine

import com.dochai.domain.data.IntentDefinition
import com.dochai.domain.model.ConfirmMode
import com.dochai.domain.model.EngineEnvironment
import com.dochai.domain.model.RiskTier

sealed interface PolicyDecision {
    data object Execute : PolicyDecision
    data object Confirm : PolicyDecision
}

/**
 * Risk-tier policy (Section 11.5).
 *  Tier 0/1: run. Tier 2: confirm when any parameter was inferred. Tier 3: always confirm.
 *  Any intent may additionally demand confirmation (ALWAYS, or WHEN_IRREVERSIBLE when the result cannot be undone).
 * Ambiguity never resolves toward a higher-risk action: the engine asks before this policy is consulted.
 */
class ConfirmationPolicy {
    fun decide(intent: IntentDefinition, inferred: Boolean, env: EngineEnvironment): PolicyDecision = when {
        intent.risk == RiskTier.SENSITIVE -> PolicyDecision.Confirm
        intent.confirm == ConfirmMode.ALWAYS -> PolicyDecision.Confirm
        intent.confirm == ConfirmMode.WHEN_IRREVERSIBLE && !env.historySaved -> PolicyDecision.Confirm
        intent.risk == RiskTier.PERSISTENT && inferred -> PolicyDecision.Confirm
        else -> PolicyDecision.Execute
    }
}
