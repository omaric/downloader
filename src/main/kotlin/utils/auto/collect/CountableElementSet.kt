package utils.auto.collect

import java.util.AbstractCollection
import java.util.Objects

/**
 * A [Set] that allows duplicates, kinda. Instead of duplicates, each item has an associated
 * number. That number tells us how many times that item has been added. Permits nulls.
 *
 *
 * This was rewritten several times, extending and implementing different classes and interfaces
 * at times; namely [Map]s and Sets.
 *
 *
 * In an ideal world with a good Set, we would instead implement Set (of E) because that's what
 * this object really is: a Set. It just acts like a Map underneath. We would probably use a
 * delegate HashMap to perform all operations.
 *
 *
 * So that's how I originally implemented this: extending LinkedHashSet. This caused issues
 * because the inherited Set methods didn't know about the delegate and operated on an empty Set,
 * returning wrong data and throwing exceptions. A smart man would have just overridden those
 * methods. I was not smart.
 *
 *
 * I erased everything and tried implementing this as a Set of map entries. That was a huge
 * mistake since find/remove/contains return a pair/Map.Entry. The inherited methods were stupid and
 * couldn't be overridden.
 *
 *
 *  Next I tried just using a delegate (no inheritance), but implementing some collection
 * interface really is beneficial so that we can use for-each. We also would at least get the
 * interface for other Collection methods, if not the code as well. Those could be useful in the
 * future.
 *
 *
 * I tried extending a Map so some of the Set methods would be implemented for us.
 * All I really cared about was the good methods of Set like add(), addAll(), contains(), and
 * removeAll(). But it turns out those work differently in Maps, which aren't even Collections.
 * For example, Map::remove() returns an Object, not a boolean. This could cause confusion.
 * Furthermore, callers could access the Map-specific methods, like Map::put(k,v) which
 * caused more confusion.
 *
 *
 * This was the best version so far because it worked and inherited some useful code. But I
 * could do better.
 *
 *
 * Again, what it comes down to is that this is a Set with List capabilities. I just don't like Sets,
 * so I decided to define my own Set-like interface. And since I wanted to reutilize Java Collection
 * code, AbstractCollection was the best compromise. I defined all the collection methods I liked, but
 * I didn't have to implement Set and Map methods I don't like.
 *
 * Actually, I should've just extended a List for counting dupes stuff. I don't need to keep track of dupes
 * for most things. The only time I actually count the total of items including dupes (getTotalSum()) I don't
 * really need the dupes. If I find out I do, then I could just use the new extended List type and create a
 * method removeDupes() to convert it to a simple Set.
 *
 * TODO: Convert this to a subtype of Set! Remove delegate!
 */
open class CountableElementSet<E> : AbstractCollection<E?> {
    private val delegate = HashMap<E?, Int?>()

    /** Constructs a new empty set with default capacity and load factor.  */
    constructor() : super()

    /**
     * Constructs a new set containing all the elements in c and the appropriate counts.
     */
    constructor(collection: MutableCollection<out E?>) : super() {
        // First set up everything.
        // First convert the collection to a set of map entries
        // This is beautiful and was time-consuming. I don't want to delete it.
        //    Set<AbstractMap.SimpleEntry<E, Integer>> setOfMapEntries =
        //        collection.stream()
        //            .map(item -> new AbstractMap.SimpleEntry<E, Integer>(item, 0))
        //            .collect(Collectors.toSet());

        // calls the super.addAll() which calls our add()
        this.addAll(collection)
    }

    // SPECIAL METHODS
    /**
     * The number of elements, including dupes. We could cache this, but we don't use this.
     */
    fun getTotalSum(): Int
    {
        // This could be streamed if we wanted to show off
        var total = 0
        for (key in delegate.keys) {
            total += delegate[key]!!
        }
        return total
    }

    /** Get the number of a particular element.  */
    fun getOccurrences(e: E?): Int {
        return delegate[e]!!
    }

    fun getMostFrequent(): E? {
        if (this.isEmpty()) {
            return null
        }

        // Get the first element
        var mostFrequent = delegate.keys.iterator().next()
        var frequency: Int = delegate[mostFrequent]!!

        // Update if any other elements occur more often
        for (ele in delegate.keys) {
            if (delegate[ele]!! > frequency) {
                mostFrequent = ele
                frequency = delegate[ele]!!
            }
        }

        return mostFrequent
    }

    //////////////////// ABSTRACTCOLLECTION METHODS ////////////////////
    /**
     * Adds the specified element to this set if it is not already present. If the element is already
     * present, this updates the number of occurrences of that element.
     *
     * @param e element to be added to this set
     * @return <tt>true</tt> if this set did not already contain the specified
     * element
     */
    override fun add(e: E?): Boolean {
        // Get 0 if not in map
        val i = delegate.getOrDefault(e, 0)!!
        // increase count
        delegate[e] = i + 1
        // return true if was 0
        return i == 0
    }

    /**
     * Returns an iterator. This is used for all the Collection methods we don't override (e.g.
     * retainAll, toArray, etc.). It's okay for those methods to operate on the keySet because they
     * will only use next(), hasNext() and remove(). Calling remove() on an Iterator is stupid, but
     * will perform the right operation with decent efficiency, so it's fine.
     */
    override fun iterator(): MutableIterator<E?> {
        return delegate.keys.iterator()
    }

    //////////////////// OVERRIDDEN ABSTRACTCOLLECTION METHODS ////////////////////
    /**
     * Removes all occurrences of an element, if present. Returns true if set was modified.
     * Reimplemented in CountableElementSet for efficiency.
     */
    override fun remove(e: E?): Boolean {
        return (delegate.remove(e) != null)
    }

    /**
     * Removes from this set all of its elements that are contained in the specified collection.
     * If the specified collection is also a set, this operation effectively
     * modifies this set so that its value is the asymmetric set difference of the two sets.
     * Reimplemented in CountableElementSet because our version is more efficient and because
     * this method actually does get called [does it?], unlike retainAll().
     */
    override fun removeAll(c: Collection<E?>): Boolean {
        Objects.requireNonNull(c)

        var modified = false
        for (key in c) {
            if (this.remove(key)) {
                modified = true
            }
        }
        return modified
    }

    /**
     * Returns <tt>true</tt> if this set contains the specified element. Reimplemented because its
     * more efficient this way.
     */
    override fun contains(key: E?): Boolean {
        return delegate.containsKey(key)
    }

    override val size: Int
        get() = delegate.size
}
