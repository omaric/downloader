package utils.rabbit

import java.util.AbstractQueue
import java.util.LinkedList

/**
 * We could make this generic but for now let's make it a non-null-permitting decrementing queue
 * tied to CommandTrio. Decrementing means that you can't add to it, only pop off items.
 *
 *
 * Did we need this? Probably not. But this is the only queue I know that is not
 * null-permitting, and by limiting the methods to just Queue methods, it's easier to use.
 */
class CommandTrioQueue private constructor() : AbstractQueue<CommandTrio?>() {
    // TODO Make non-nullable and consider implementing with a concrete queue type.
    private var delegate: MutableList<CommandTrio?>? = null

    /** Returns a view of the queue without the first element.  */
    fun sublist(): CommandTrioQueue {
        check(delegate!!.isNotEmpty()) { "Queue is empty." }

        // Copy the delegate and remove the head
        val smaller = LinkedList<CommandTrio?>(delegate!!)
        smaller.remove()
        return build(smaller)
    }

    /**
     * Throws an exception because queue is decrementing.
     * @Deprecated
     */
    @Deprecated("")
    override fun offer(commandTrio: CommandTrio?): Boolean {
        throw UnsupportedOperationException("Queue is immutable")
    }

    /**
     * Retrieves and removes the head of this queue,
     * or returns `null` if this queue is empty.
     *
     * @return the head of this queue, or `null` if this queue is empty
     */
    override fun poll(): CommandTrio? {
        return if (delegate!!.isEmpty()) {
            null
        } else {
            delegate!!.removeAt(0)
        }
    }

    /**
     * Retrieves, but does not remove, the head of this queue,
     * or returns `null` if this queue is empty.
     *
     * @return the head of this queue, or `null` if this queue is empty
     */
    override fun peek(): CommandTrio {
        return delegate!![0]!!
    }

    /**
     * Returns an (immutable) iterator over the elements contained in this collection.
     *
     * @return an iterator over the elements contained in this collection
     */
    override fun iterator(): MutableIterator<CommandTrio?> {
        return delegate!!.iterator()
    }

    /** Returns the number of elements in the queue.  */
    override val size: Int
        get() = delegate!!.size

    companion object {
        /** Create a new CommandTrioQueue from a LinkedList.  */
        fun build(builder: LinkedList<CommandTrio?>?): CommandTrioQueue {
            val toReturn = CommandTrioQueue()
            toReturn.delegate = builder
            return toReturn
        }

        /**
         * Returns a new CommandTrioQueue that joins a CommandTrio with an old queue. Arguments cannot
         * be null.
         */
        fun join(car: CommandTrio, cdr: CommandTrioQueue): CommandTrioQueue {
            val toReturn = CommandTrioQueue()
            toReturn.delegate = LinkedList<CommandTrio?>()
            toReturn.delegate!!.add(car)
            toReturn.delegate!!.addAll(cdr)

            return toReturn
        }
    }
}
