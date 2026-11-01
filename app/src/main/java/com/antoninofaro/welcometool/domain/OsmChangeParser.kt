package com.antoninofaro.welcometool.domain

import com.antoninofaro.welcometool.data.model.ChangedElement
import com.antoninofaro.welcometool.data.model.ChangedElementGroup
import java.io.StringReader
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory

object OsmChangeParser {
    fun parse(xmlString: String): ChangedElementGroup {
        val creates = mutableListOf<ChangedElement>()
        val modifies = mutableListOf<ChangedElement>()
        val deletes = mutableListOf<ChangedElement>()

        try {
            val state = ParserState()
            val factory = XmlPullParserFactory.newInstance()
            factory.isNamespaceAware = true
            val parser = factory.newPullParser()
            parser.setInput(StringReader(xmlString))

            var eventType = parser.eventType
            while (eventType != XmlPullParser.END_DOCUMENT) {
                when (eventType) {
                    XmlPullParser.START_TAG ->
                        processStartTag(parser, state)

                    XmlPullParser.END_TAG ->
                        processEndTag(
                            parser, state, creates, modifies, deletes
                        )
                }
                eventType = parser.next()
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        return ChangedElementGroup(creates, modifies, deletes)
    }

    private class ParserState {
        var currentAction: String? = null
        var currentElementId: Long? = null
        var currentElementType: String? = null
        var currentTags = mutableMapOf<String, String>()
    }

    private fun processStartTag(parser: XmlPullParser, state: ParserState) {
        when (parser.name) {
            "create", "modify", "delete" ->
                state.currentAction = parser.name

            "node", "way", "relation" -> {
                state.currentElementType = parser.name
                state.currentElementId =
                    parser.getAttributeValue(null, "id")
                        ?.toLongOrNull()
                state.currentTags = mutableMapOf()
            }

            "tag" -> {
                val k = parser.getAttributeValue(null, "k")
                val v = parser.getAttributeValue(null, "v")
                if (k != null && v != null) {
                    state.currentTags[k] = v
                }
            }
        }
    }

    private fun processEndTag(
        parser: XmlPullParser,
        state: ParserState,
        creates: MutableList<ChangedElement>,
        modifies: MutableList<ChangedElement>,
        deletes: MutableList<ChangedElement>
    ) {
        when (parser.name) {
            "create", "modify", "delete" ->
                state.currentAction = null

            "node", "way", "relation" -> {
                emitElement(state, creates, modifies, deletes)
                state.currentElementId = null
                state.currentElementType = null
            }
        }
    }

    private fun emitElement(
        state: ParserState,
        creates: MutableList<ChangedElement>,
        modifies: MutableList<ChangedElement>,
        deletes: MutableList<ChangedElement>
    ) {
        val action = state.currentAction ?: return
        val id = state.currentElementId ?: return
        val type = state.currentElementType ?: return
        val element = ChangedElement(
            type = type,
            id = id,
            action = action,
            tags = state.currentTags.toMap()
        )
        when (action) {
            "create" -> creates.add(element)
            "modify" -> modifies.add(element)
            "delete" -> deletes.add(element)
        }
    }
}
