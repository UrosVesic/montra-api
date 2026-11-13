package com.urosvesic.montra.api.category.client

import com.urosvesic.montra.api.category.model.ReceiptCategory
import org.springaicommunity.typesafe.TypeSafeClient
import org.springaicommunity.typesafe.question.Choice
import org.springaicommunity.typesafe.question.SystemOneRequest
import org.springaicommunity.typesafe.response.ChoiceAnswer
import org.springframework.stereotype.Component

/** Asks Jev (TypeSafe AI System One) which category a receipt belongs to. */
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
