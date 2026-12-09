/**
 * The JDK as the browser build needs it: classes and methods TeaVM's class library lacks, written
 * for a single-threaded page where Java threads are coroutines.
 *
 * <ul>
 *   <li>{@code chromium.classlib.substitutes.<package>.T<Name>} stands in for {@code <package>.<Name>};
 *   <li>{@code chromium.classlib.additions.<package>.<Name>Additions} adds methods to a class TeaVM
 *       has ({@link chromium.classlib.InstanceMethod});
 *   <li>{@link chromium.classlib.Removed} is what code the build strips turns into.
 * </ul>
 *
 * <p>The code runs on a desktop JVM too, which is how its tests run. Nothing here may be copied
 * from the JDK: it's written fresh against the documented behaviour.
 */
@NullMarked
package chromium.classlib;

import org.jspecify.annotations.NullMarked;
