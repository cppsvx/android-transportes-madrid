package com.vxmad.transport.tools.detekt

import dev.detekt.api.Config
import dev.detekt.api.Entity
import dev.detekt.api.Finding
import dev.detekt.api.Rule
import org.jetbrains.kotlin.lexer.KtTokens
import org.jetbrains.kotlin.psi.KtBinaryExpression
import org.jetbrains.kotlin.psi.KtCallExpression
import org.jetbrains.kotlin.psi.KtExpression
import org.jetbrains.kotlin.psi.KtLiteralStringTemplateEntry
import org.jetbrains.kotlin.psi.KtNameReferenceExpression
import org.jetbrains.kotlin.psi.KtNamedFunction
import org.jetbrains.kotlin.psi.KtStringTemplateExpression
import org.jetbrains.kotlin.psi.KtValueArgument

/** The functions whose first argument is a text for the user. */
private val textFunctions = setOf("Text", "BasicText")

/** The parameters and properties, of Compose and of the components of the app, with a text for the user. */
private val textNames = setOf(
    "contentDescription",
    "label",
    "message",
    "onClickLabel",
    "placeholder",
    "stateDescription",
    "subtitle",
    "text",
    "title",
)

/**
 * Finds texts for the user that are written in the code of a screen and not in the string resources, so they
 * would not be translated. The lint of Android only finds them in XML files.
 *
 * It looks only at the literal itself: a text that comes from a variable is not found. Signs without letters
 * are fine, and so are the previews.
 */
class HardcodedText(config: Config) : Rule(config, "A text for the user has to be in the string resources.") {
    override fun visitNamedFunction(function: KtNamedFunction) {
        val isPreview = function.annotationEntries.any { annotation ->
            val name = annotation.shortName?.asString().orEmpty()
            name.endsWith("Preview") || name.endsWith("Previews")
        }
        if (!isPreview) super.visitNamedFunction(function)
    }

    override fun visitCallExpression(expression: KtCallExpression) {
        super.visitCallExpression(expression)
        val function = expression.calleeExpression?.text
        expression.valueArguments.filterIsInstance<KtValueArgument>().forEachIndexed { index, argument ->
            val name = argument.getArgumentName()?.asName?.asString()
            val isText = if (name == null) index == 0 && function in textFunctions else name in textNames
            if (isText) check(argument.getArgumentExpression())
        }
    }

    /** Such as `contentDescription = "Back"` inside `semantics { }`. */
    override fun visitBinaryExpression(expression: KtBinaryExpression) {
        super.visitBinaryExpression(expression)
        val name = (expression.left as? KtNameReferenceExpression)?.getReferencedName()
        if (expression.operationToken == KtTokens.EQ && name in textNames) check(expression.right)
    }

    private fun check(value: KtExpression?) {
        val literal = value as? KtStringTemplateExpression ?: return
        val hasLetters = literal.entries.filterIsInstance<KtLiteralStringTemplateEntry>()
            .any { entry -> entry.text.any(Char::isLetter) }
        if (hasLetters) report(Finding(Entity.from(literal), "${literal.text} has to be in the string resources."))
    }
}
