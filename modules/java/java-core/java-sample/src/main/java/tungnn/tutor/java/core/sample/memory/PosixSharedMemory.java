package tungnn.tutor.java.core.sample.memory;

import static java.lang.foreign.ValueLayout.*;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;

public final class PosixSharedMemory implements AutoCloseable {

    private static final Linker LINKER = Linker.nativeLinker();
    private static final SymbolLookup LIBC = LINKER.defaultLookup();

    private static final boolean MAC_OS = System.getProperty("os.name").startsWith("Mac");

    // O_CREAT differs between Linux and macOS; the other constants below are the same on both
    private static final int O_CREAT = MAC_OS ? 0x200 : 0x40;
    private static final int O_RDWR = 0x02;

    private static final int PROT_READ = 0x01;
    private static final int PROT_WRITE = 0x02;

    private static final int MAP_SHARED = 0x01;

    // macOS declares shm_open(const char *, int, ...): without firstVariadicArg the mode is passed
    // in the wrong place on arm64
    private static final MethodHandle SHM_OPEN = downcall(
            "shm_open",
            FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT),
            MAC_OS ? new Linker.Option[] {Linker.Option.firstVariadicArg(2)} : new Linker.Option[0]);

    private static final MethodHandle SHM_UNLINK = downcall("shm_unlink", FunctionDescriptor.of(JAVA_INT, ADDRESS));

    private static final MethodHandle FTRUNCATE =
            downcall("ftruncate", FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_LONG));

    private static final MethodHandle MMAP = downcall(
            "mmap", FunctionDescriptor.of(ADDRESS, ADDRESS, JAVA_LONG, JAVA_INT, JAVA_INT, JAVA_INT, JAVA_LONG));

    private static final MethodHandle MUNMAP = downcall("munmap", FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_LONG));

    private static final MethodHandle CLOSE = downcall("close", FunctionDescriptor.of(JAVA_INT, JAVA_INT));

    private final String name;
    private final long size;
    private final int fd;
    private final MemorySegment memory;

    private PosixSharedMemory(String name, long size, int fd, MemorySegment memory) {
        this.name = name;
        this.size = size;
        this.fd = fd;
        this.memory = memory;
    }

    public static PosixSharedMemory create(String name, long size) throws Throwable {

        try (Arena arena = Arena.ofConfined()) {
            MemorySegment nativeName = arena.allocateFrom(name);

            // macOS allows ftruncate only once per object, so drop a segment left over by an earlier run
            int stale = (int) SHM_UNLINK.invokeExact(nativeName);

            int fd = (int) SHM_OPEN.invokeExact(nativeName, O_CREAT | O_RDWR, 0600);

            if (fd == -1) {
                throw new IllegalStateException("shm_open failed");
            }

            int result = (int) FTRUNCATE.invokeExact(fd, size);

            if (result == -1) {
                int closed = (int) CLOSE.invokeExact(fd);
                throw new IllegalStateException("ftruncate failed");
            }

            MemorySegment address = (MemorySegment)
                    MMAP.invokeExact(MemorySegment.NULL, size, PROT_READ | PROT_WRITE, MAP_SHARED, fd, 0L);

            requireMapped(address, fd);

            // mmap returns an unbounded address segment.
            MemorySegment memory = address.reinterpret(size);

            return new PosixSharedMemory(name, size, fd, memory);
        }
    }

    public static PosixSharedMemory open(String name, long size) throws Throwable {

        try (Arena arena = Arena.ofConfined()) {
            MemorySegment nativeName = arena.allocateFrom(name);

            int fd = (int) SHM_OPEN.invokeExact(nativeName, O_RDWR, 0);

            if (fd == -1) {
                throw new IllegalStateException("shm_open failed");
            }

            MemorySegment address = (MemorySegment)
                    MMAP.invokeExact(MemorySegment.NULL, size, PROT_READ | PROT_WRITE, MAP_SHARED, fd, 0L);

            requireMapped(address, fd);

            MemorySegment memory = address.reinterpret(size);

            return new PosixSharedMemory(name, size, fd, memory);
        }
    }

    private static void requireMapped(MemorySegment address, int fd) throws Throwable {
        // MAP_FAILED is (void *) -1
        if (address.address() == -1) {
            int closed = (int) CLOSE.invokeExact(fd);
            throw new IllegalStateException("mmap failed");
        }
    }

    private static MethodHandle downcall(String name, FunctionDescriptor descriptor, Linker.Option... options) {
        MemorySegment symbol =
                LIBC.find(name).orElseThrow(() -> new IllegalStateException("Native function not found: " + name));

        return LINKER.downcallHandle(symbol, descriptor, options);
    }

    public MemorySegment memory() {
        return memory;
    }

    public void unlink() throws Throwable {
        try (Arena arena = Arena.ofConfined()) {
            MemorySegment nativeName = arena.allocateFrom(name);

            int result = (int) SHM_UNLINK.invokeExact(nativeName);

            if (result == -1) {
                throw new IllegalStateException("shm_unlink failed");
            }
        }
    }

    @Override
    public void close() throws Exception {
        try {
            // invokeExact needs the int return type spelled out, otherwise it throws WrongMethodTypeException
            int unmapped = (int) MUNMAP.invokeExact(memory, size);
            int closed = (int) CLOSE.invokeExact(fd);
            if (unmapped == -1 || closed == -1) {
                throw new IllegalStateException("Failed to release shared memory " + name);
            }
        } catch (Throwable e) {
            throw new Exception(e);
        }
    }
}
