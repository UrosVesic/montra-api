package com.urosvesic.montra.api.category.client

import com.urosvesic.montra.api.category.model.ReceiptCategory
import org.springaicommunity.typesafe.TypeSafeClient
import org.springaicommunity.typesafe.exception.TypeSafeErrorDetail
import org.springaicommunity.typesafe.question.Choice
import org.springaicommunity.typesafe.question.Question
import org.springaicommunity.typesafe.question.SystemOneRequest
import org.springaicommunity.typesafe.response.Answer
import org.springaicommunity.typesafe.response.ChoiceAnswer
import org.springaicommunity.typesafe.response.SystemOneResponse
import org.springaicommunity.typesafe.response.Usage
import org.springframework.aot.hint.annotation.RegisterReflectionForBinding
import org.springframework.stereotype.Component

/**
 * Asks Jev (TypeSafe AI System One) which category a receipt belongs to.
 *
 * The TypeSafe SDK ships no GraalVM metadata, so its JSON records are registered here
 * for the native image (otherwise Jackson fails on `getRecordComponents`).
 */
@RegisterReflectionForBinding(
    classNames = ["org.springaicommunity.typesafe.response.AnswerDeserializer"],
    classes = [
        SystemOneRequest::class,
        Choice::class,
        Question::class,
        SystemOneResponse::class,
        Answer::class,
        ChoiceAnswer::class,
        Usage::class,
        TypeSafeErrorDetail::class,
    ],
)
@Component
class JevCategoryClient(
    private val typeSafe: TypeSafeClient,
) {
    private val question: Choice =
        Choice
            .builder()
            .instructions("What is the spending category of this purchase receipt? It can be from any country and in any language.")
            .apply { ReceiptCategory.entries.forEach { option(it.name, it.description) } }
            .build()

    fun categorize(state: Map<String, Any?>): ChoiceAnswer {
        val request =
            SystemOneRequest
                .builder()
                .state(state)
                .question(QUESTION_KEY, question)
                .build()
        return typeSafe.systemOne(request).choice(QUESTION_KEY)
    }

    private companion object {
        const val QUESTION_KEY = "category"
    }
}
