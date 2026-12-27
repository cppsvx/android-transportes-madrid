package com.vxmad.transport.tools.detekt

import dev.detekt.api.RuleName
import dev.detekt.api.RuleSet
import dev.detekt.api.RuleSetId
import dev.detekt.api.RuleSetProvider

/** The rules of this project. Detekt finds it by its name in `META-INF/services`. */
class TransportRuleSetProvider : RuleSetProvider {
    override val ruleSetId = RuleSetId("transport")

    override fun instance() = RuleSet(ruleSetId, mapOf(RuleName("HardcodedText") to ::HardcodedText))
}
