package io.github.bookresolver.domain.service

import io.github.bookresolver.domain.model.book.Book
import kotlin.math.ceil

public class BkTreeCandidateIndex(books: List<Book>) {
    private class Node(val title: String, val books: MutableList<Book>) {
        val children: MutableMap<Int, Node> = mutableMapOf()
    }

    private var root: Node? = null
    private var maxTitleLength: Int = 0

    init {
        books.forEach { book ->
            val title = BookMatcher.normalize(book.title)
            maxTitleLength = maxOf(maxTitleLength, title.codePointCount(0, title.length))
            var node = root
            if (node == null) {
                root = Node(title, mutableListOf(book))
            } else {
                while (node != null) {
                    val distance = BookMatcher.distance(title, node.title)
                    if (distance == 0) {
                        node.books.add(book)
                        break
                    }
                    val child = node.children[distance]
                    if (child == null) {
                        node.children[distance] = Node(title, mutableListOf(book))
                        break
                    }
                    node = child
                }
            }
        }
    }

    public fun candidates(book: Book): List<Book> {
        val title = BookMatcher.normalize(book.title)
        val titleLength = title.codePointCount(0, title.length)
        val minimumTitleSimilarity = 2 * BookMatcher.THRESHOLD - 1
        val radius = ceil((1 - minimumTitleSimilarity) * maxOf(titleLength, maxTitleLength)).toInt()
        val pending = ArrayDeque<Node>()
        root?.let { pending.add(it) }
        val matches = mutableListOf<Book>()
        while (pending.isNotEmpty()) {
            val node = pending.removeLast()
            val distance = BookMatcher.distance(title, node.title)
            if (distance <= radius) matches.addAll(node.books.filter { it.id != book.id })
            node.children.forEach { (edge, child) ->
                if (edge in distance - radius..distance + radius) pending.add(child)
            }
        }
        return matches.sortedBy { it.id }
    }
}
