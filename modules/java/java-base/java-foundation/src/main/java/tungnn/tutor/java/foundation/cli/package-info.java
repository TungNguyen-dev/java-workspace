/**
 * Parsing of command line arguments without third-party libraries.
 *
 * <p>Describe the options in an {@link tungnn.tutor.java.foundation.cli.ArgsSpec}, with names written without the
 * leading {@code --}, and pass it to {@link tungnn.tutor.java.foundation.cli.ArgsUtils#parse}. Mistakes of the user are
 * reported as {@link java.lang.IllegalArgumentException}. A broken spec, or asking the result for a name the spec does
 * not declare, is a programming error and throws {@link java.lang.IllegalStateException}.
 *
 * <p>Not supported: short options, mandatory options and generated usage text.
 */
package tungnn.tutor.java.foundation.cli;
