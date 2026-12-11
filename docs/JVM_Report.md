# JVM Report

How the Java Virtual Machine loads, stores and runs MediTrack. Every example comes from this project, and every log line and timing below was produced on the development machine: Eclipse Temurin **21.0.13** (HotSpot 64-Bit Server VM), Windows 11, 15.4 GB RAM, with the code compiled using `--release 17`. The commands are listed at the end so the results can be reproduced.

## Contents

- [1. From source code to a running program](#1-from-source-code-to-a-running-program)
- [2. JDK, JRE and JVM](#2-jdk-jre-and-jvm)
- [3. Class Loader](#3-class-loader)
- [4. Runtime Data Areas](#4-runtime-data-areas)
- [5. Execution Engine](#5-execution-engine)
- [6. JIT Compiler vs Interpreter](#6-jit-compiler-vs-interpreter)
- [7. Write Once, Run Anywhere](#7-write-once-run-anywhere)
- [8. Commands used in this report](#8-commands-used-in-this-report)

## 1. From source code to a running program

```mermaid
flowchart LR
    A["Main.java, Patient.java ...<br/>(source code)"] -->|javac --release 17| B["Main.class, Patient.class ...<br/>(bytecode, class file version 61)"]
    B -->|java -cp out ...Main| C
    subgraph C["JVM (one per running program)"]
        direction TB
        L["Class Loader<br/>load, link, initialise"] --> R["Runtime Data Areas<br/>heap, method area, stacks, PC registers"]
        R --> E["Execution Engine<br/>interpreter, JIT compiler, garbage collector"]
        E --> N["Native interface (JNI)<br/>files, console, threads of the OS"]
    end
```

1. `javac` compiles each `.java` file into a `.class` file of **bytecode**: instructions for the JVM, not for a real processor.
2. `java` starts a JVM, which **loads** `com.airtribe.meditrack.Main` and then every other class the moment it is first needed.
3. The **execution engine** runs the bytecode, first by interpreting it and then, for code that runs often, by compiling it to machine code.

## 2. JDK, JRE and JVM

| | What it is | Contains | Needed to |
|---|---|---|---|
| **JVM** | The virtual machine that runs bytecode | class loader, runtime data areas, execution engine | run any Java program |
| **JRE** | Java Runtime Environment | the JVM + the standard library (`java.base`, `java.sql`, ...) | run a compiled program |
| **JDK** | Java Development Kit | the JRE + tools: `javac`, `java`, `javap`, `javadoc`, `jar`, `jshell` ... | develop: compile, inspect, document |

MediTrack needs the JDK: `javac` to compile, `javadoc` for the [API docs](javadoc/index.html), and `javap` for the bytecode shown in section 5.

## 3. Class Loader

The class loader subsystem finds a class's bytecode, turns it into a runtime class, and prepares it for use. It works in three phases.

### 3.1 Loading, linking and initialisation

| Phase | What happens | MediTrack example |
|---|---|---|
| **Loading** | The loader finds the bytes (a `.class` file, the JDK's module image, or the CDS archive) and creates the class's internal representation plus a `java.lang.Class` object. | `com/airtribe/meditrack/entity/Patient.class` is read from `out/`. |
| **Linking: verification** | The bytecode verifier checks the class is safe: correct types on the operand stack, no jumps outside a method, valid constant-pool references. | Verifying `Main` already loads `InvalidDataException` and `AppointmentNotFoundException`, because its `catch` blocks name them (see 3.3). |
| **Linking: preparation** | Memory for `static` fields is set up with default values (0, `null`, `false`). | `AppConfig.INSTANCE` is `null` for a moment. |
| **Linking: resolution** | Symbolic references ("class `Validator`, method `validateName`") become direct references. HotSpot does this lazily, on first use. | The first call to `Validator.validateName`. |
| **Initialisation** | Static field initialisers and `static { }` blocks run, top to bottom, **exactly once**, and the JVM makes this thread-safe. | `AppConfig`'s static block builds the eager Singleton; `DateUtil`'s builds the 16 daily slots; `AIHelper`'s compiles the symptom keyword patterns. |

Initialisation is triggered by first *active use*: creating an object, calling a static method, or reading a non-constant static field. That is why `AppConfig` is an **eager** Singleton that needs no lock (the JVM guarantees its static block runs once), while `IdGenerator` is a **lazy** Singleton that needs double-checked locking to be thread-safe.

A `static final` field holding a compile-time constant, such as `Constants.TAX_RATE = 0.18`, is copied into the using class by `javac`, so reading it does not even load `Constants`.

### 3.2 The three built-in class loaders and delegation

| Loader | Loads | In MediTrack |
|---|---|---|
| **Bootstrap** (built into the JVM, written in native code) | the core module `java.base`: `java.lang.String`, `java.util.ArrayList`, `java.time.LocalDate` ... | shown as `null` in Java code |
| **Platform** | other Java SE modules: `java.sql`, `java.net.http` ... | `java.sql.Date` (used only by the concepts demo) |
| **Application** (system) | everything on the class path, here the `out` folder | every `com.airtribe.meditrack` class |

Menu option 8 (Java concepts demo) prints this from the running program:

```text
-- 8. Class loaders (see docs/JVM_Report.md)
  com.airtribe.meditrack.Main -> app class loader
  java.sql.Date               -> platform class loader
  java.lang.String            -> null (null means the bootstrap class loader)
  parent of the app loader    -> platform
```

The loaders use the **parent-delegation model**: when the application loader is asked for a class, it first asks its parent (platform), which first asks *its* parent (bootstrap). A loader only looks for the class itself if its parents cannot find it. Two consequences:

- **Security:** a file called `java/lang/String.class` placed in `out/` is never used, because the bootstrap loader finds the real `String` first.
- **One copy:** each class is loaded once, by the loader nearest the top that can find it.

### 3.3 Lazy loading, seen in the class-load log

`-Xlog:class+load` prints a line for every class the JVM loads, with where it came from:

```text
[0.024s][info][class,load] java.lang.Object source: shared objects file
[0.025s][info][class,load] java.lang.String source: shared objects file
[0.061s][info][class,load] com.airtribe.meditrack.Main source: file:/S:/Airtribe/MediTrack/out/
[0.061s][info][class,load] com.airtribe.meditrack.util.ConsoleInput$InputClosedException source: file:/S:/Airtribe/MediTrack/out/
[0.063s][info][class,load] com.airtribe.meditrack.exception.InvalidDataException source: file:/S:/Airtribe/MediTrack/out/
[0.064s][info][class,load] com.airtribe.meditrack.exception.AppointmentNotFoundException source: file:/S:/Airtribe/MediTrack/out/
```

| Run | Classes loaded in total | From the CDS archive | MediTrack classes |
|---|---|---|---|
| `Main --help` (prints the usage and exits) | 512 | 502 | 7 |
| `Main --loadData`, run the concepts demo, exit | 1,324 | - | 76 (including lambda classes) |

What this shows:

- **Classes are loaded on demand.** `--help` never creates a patient, so `Patient`, `DataStore` and the services are never loaded: only `Main` and the 6 types its verifier needs.
- In the full session, `AppConfig` is loaded at 0.151 s, when `Main` first uses it, and `java.sql.Date` only at 0.305 s, from `jrt:/java.sql`, when the demo touches it:

  ```text
  [0.151s][info][class,load] com.airtribe.meditrack.config.AppConfig source: file:/S:/Airtribe/MediTrack/out/
  [0.305s][info][class,load] java.sql.Date source: jrt:/java.sql
  ```
- **Class Data Sharing (CDS):** 502 of the 512 classes came from the "shared objects file", a pre-parsed archive of JDK classes that the JVM maps into memory instead of loading and verifying them again. This is the "sharing" in `java -version` ("mixed mode, sharing"), and it is why the JVM starts in a few hundredths of a second.

## 4. Runtime Data Areas

When MediTrack runs, the JVM divides its memory into these areas:

```mermaid
flowchart TB
    subgraph Shared["Shared by all threads"]
        H["Heap<br/>every object: Patient, Doctor, Appointment, Bill,<br/>the LinkedHashMap inside each DataStore, Strings, BillSummary"]
        M["Method Area (Metaspace in HotSpot)<br/>class metadata, bytecode of every method,<br/>runtime constant pool"]
    end
    subgraph T1["Thread: main (the console menu)"]
        S1["JVM stack<br/>one frame per active method call"]
        P1["PC register"]
        N1["Native method stack"]
    end
    subgraph T2["Thread: meditrack-reminders (the Timer)"]
        S2["JVM stack"]
        P2["PC register"]
        N2["Native method stack"]
    end
```

| Area | Shared or per thread | Holds | MediTrack example |
|---|---|---|---|
| **Heap** | shared | all objects and arrays; cleaned by the garbage collector | Every `Patient`, its `ArrayList` of allergies and its `EmergencyContact`; the `LinkedHashMap` inside `DataStore<Patient>`; each `BillSummary`. |
| **Method area** (Metaspace) | shared | per-class data: field and method descriptions, the bytecode, the runtime constant pool | The bytecode of `AppointmentService.bookAppointment`, and the constant `"appointment time must be in the future: "`. |
| **JVM stack** | one per thread | one **frame** per method call, with its local variables and operand stack; the frame disappears when the method returns | During `bookAppointment(1006, 101, ...)`: the `int` parameters themselves, plus *references* to the `Patient` and `Doctor` objects on the heap. |
| **PC register** | one per thread | the address of the bytecode instruction the thread is executing | The `main` thread is inside `ConsoleInput.readLine` while the reminder thread is inside `ReminderService.checkUpcoming`: two different positions at once. |
| **Native method stack** | one per thread | frames of native (C/C++) code called from Java | Reading the keyboard in `System.in`, `Files.newBufferedReader`, `Thread.sleep`. |

### 4.1 Where one action's data goes

Registering a patient, `patientService.registerPatient("Kavya Reddy", 31, "9876543216", null)`:

1. A new **frame** for `registerPatient` is pushed on the `main` thread's stack. The `int 31` sits directly in the frame; `"Kavya Reddy"` is a *reference* to a `String` object on the heap.
2. `new Patient(...)` allocates the `Patient` object on the **heap**. Its constructor chain (`Patient` to `Person` to `MedicalEntity`) pushes and pops three more frames.
3. `MedicalEntity.OBJECTS_CREATED` is `static`: there is one counter for the whole class, not one per object. (Since JDK 8 HotSpot keeps static fields with the class's `java.lang.Class` object on the heap; the class's *metadata* lives in Metaspace.)
4. `patients.add(patient)` stores a reference in the `LinkedHashMap` on the heap. When `registerPatient` returns, its frame is popped, but the patient lives on because the map still refers to it.
5. Once nothing refers to an object any more (for example a deleted patient with no appointments), the **garbage collector** can free it.

### 4.2 Errors that point at a memory area

| Error | Area | When |
|---|---|---|
| `StackOverflowError` | JVM stack | Recursion that never ends, for example a `toString()` that calls itself. MediTrack has no recursion. |
| `OutOfMemoryError: Java heap space` | Heap | More live objects than `-Xmx` allows. |
| `OutOfMemoryError: Metaspace` | Method area | Far too many classes loaded, usually through runaway class generation. |

### 4.3 Sizes on this machine

```text
> java -XshowSettings:vm -version
VM settings:
    Max. Heap Size (Estimated): 3.84G
    Using VM: OpenJDK 64-Bit Server VM
```

The default maximum heap is a quarter of physical memory (15.4 GB / 4 = 3.84 GB). Metaspace has no limit by default (`MaxMetaspaceSize` = 18446744073709551615, the largest 64-bit value), so it grows with the number of classes. The collector is **G1**, chosen automatically. The whole `TestRunner` needed one minor collection:

```text
> java -Xlog:gc -cp out com.airtribe.meditrack.test.TestRunner
[0.009s][info][gc] Using G1
[0.494s][info][gc] GC(0) Pause Young (Normal) (G1 Evacuation Pause) 22M->3M(246M) 3.854ms
```

22 MB of objects were in use; after 3.9 ms, 3 MB were still alive. Most objects die young (temporary lists, strings and `BillSummary` snapshots), which is why young collections are short.

## 5. Execution Engine

The execution engine runs the bytecode. It has three parts:

- **Interpreter:** reads one bytecode instruction at a time and carries it out. It starts immediately but does the same decoding work on every call.
- **JIT (just-in-time) compiler:** counts how often each method and loop runs. Hot code is compiled to native machine code, which then replaces the interpreted version.
- **Garbage collector:** finds objects that can no longer be reached and frees their memory (G1 here, see 4.3).

### 5.1 What bytecode looks like

`javap -c` shows the bytecode `javac` produced. `Payable.roundToTwoDecimals` rounds an amount to paise:

```java
static double roundToTwoDecimals(double amount) {
    long paise = Math.round(amount * 100.0);
    return paise / 100.0;
}
```

```text
public static double roundToTwoDecimals(double);
  Code:
     0: dload_0                     // push the parameter 'amount'
     1: ldc2_w        #11           // push the constant 100.0
     4: dmul                        // multiply the two doubles
     5: invokestatic  #13           // Math.round:(D)J  - takes a double, returns a long
     8: lstore_2                    // store the long in local variable 2 ('paise')
     9: lload_2
    10: l2d                         // long to double: the widening conversion
    11: ldc2_w        #11           // 100.0
    14: ddiv
    15: dreturn
```

And `Bill.percent`, which narrows with an explicit cast, `int whole = (int) Math.round(rate * 100);`:

```text
     5: invokestatic  #144          // Math.round:(D)J
     8: l2i                         // long to int: the (int) cast
     9: istore_2
    11: invokedynamic #148, 0       // makeConcatWithConstants: string concatenation since Java 9
```

The casts in the source become single instructions (`l2d`, `l2i`). `javap -v` also shows `major version: 61`, the class file version of Java 17, produced by `--release 17`.

### 5.2 The JIT compiler at work

HotSpot uses **tiered compilation**. Tier 0 is the interpreter; tier 3 is the quick C1 compiler, which also collects profiling data; tier 4 is the optimising C2 compiler, which uses that profile. `-XX:+PrintCompilation` lists each compilation. This is part of the output for [`JitDemo`](../src/main/java/com/airtribe/meditrack/test/JitDemo.java), a loop over real MediTrack code (CSV escaping, phone validation, symptom matching):

```text
# columns: time since start (ms), compile ID, flags, tier, method (bytecode size)
219  355       3       com.airtribe.meditrack.util.CSVUtil::escape (146 bytes)
221  363       3       com.airtribe.meditrack.util.AIHelper::recommendSpecializations (312 bytes)
245  435 %     4       com.airtribe.meditrack.util.AIHelper::recommendSpecializations @ 95 (312 bytes)
254  449       4       com.airtribe.meditrack.util.CSVUtil::escape (146 bytes)
286  355       3       com.airtribe.meditrack.util.CSVUtil::escape (146 bytes)   made not entrant
430  493       4       com.airtribe.meditrack.util.Validator::validatePhone (61 bytes)
```

- `CSVUtil::escape` is compiled at tier 3 after about 0.2 s, then again at tier 4 (C2) 35 ms later. The tier-3 version is then **made not entrant**: new calls go to the faster C2 code.
- `%` marks **on-stack replacement (OSR)**: the loop at bytecode 95 inside `recommendSpecializations` became hot *while the method was running*, so the JVM switched that running loop to compiled code without waiting for the next call.
- The column after the time is the compilation ID, and the last column is the size of the method's bytecode.

## 6. JIT Compiler vs Interpreter

`JitDemo` runs 6 rounds of 20,000 iterations. The same program was run with the normal JVM and with `-Xint`, which turns the JIT off so that everything is interpreted:

| Round | Default (interpreter + JIT) | `-Xint` (interpreter only) |
|---|---|---|
| 1 | 672 ms | 49,010 ms |
| 2 | 497 ms | 47,347 ms |
| 3 | 543 ms | 46,761 ms |
| 4 | 567 ms | 45,306 ms |
| 5 | 556 ms | 46,557 ms |
| 6 | 519 ms | 44,292 ms |

With the JIT, the hot methods run about **90 times faster**. Round 1 is the slowest with the JIT because it still includes interpreting and compiling; from round 2 on the compiled code is used.

But for `TestRunner` the difference is small: about 640 ms with the JIT and about 650 to 700 ms with `-Xint`. Its time goes on thread start-up, waiting for the reminder `Timer`, and file I/O, and most of its code runs only a few times, which is never often enough to be worth compiling. **The JIT pays off only for code that runs many times.**

| | Interpreter | JIT compiler |
|---|---|---|
| Starts running | immediately | after a method has been called often enough |
| Speed of each call | slow: decodes every instruction every time | fast: native machine code |
| Cost | none up front | compile time and memory for the code cache |
| Optimisation | none | inlining, removing unused code, using the measured profile; can undo an optimisation that turns out wrong ("made not entrant") |
| Best for | code run once: start-up, a menu action, one CSV load | hot loops and methods: escaping thousands of CSV values, matching symptoms |

HotSpot's "mixed mode" uses both, so the program starts quickly and becomes fast where it matters.

## 7. Write Once, Run Anywhere

The `.class` files in `out/` contain bytecode, not Windows or Linux machine code. Any JVM for Java 17 or newer, on Windows, macOS or Linux, x86 or ARM, can run the same `out/` folder without recompiling: the **JVM** is platform-specific, the **bytecode** is not. `--release 17` both marks the class files as version 61 and checks that only Java 17 APIs are used, so they really do run on a Java 17 JVM.

Portable bytecode is not quite enough on its own; a program can still depend on its platform. MediTrack avoids that in these ways:

| Platform difference | What MediTrack does |
|---|---|
| Path separator `\` or `/` | builds paths with `java.nio.file.Path.resolve`, never by joining strings |
| Line endings CRLF or LF | writes lines with `BufferedWriter.newLine()`, and reads them with `readLine()`, which accepts both |
| Default character encoding | passes `StandardCharsets.UTF_8` explicitly when reading and writing CSV files |
| Console character set | prints only plain ASCII (for example "Rs." instead of the rupee sign) |
| Time zone | uses `LocalDateTime` and an injected `Clock`; tests fix the clock, so they pass in any time zone |
| PowerShell piping adds a byte-order mark | `ConsoleInput` strips it from the input |

## 8. Commands used in this report

Run from the project folder after compiling (see [Setup_Instructions.md](Setup_Instructions.md)).

```powershell
java -version
java -XshowSettings:vm -version
java "-Xlog:class+load=info:file=classload.txt" -cp out com.airtribe.meditrack.Main --help
"8`n0`nn" | java "-Xlog:class+load=info:file=classload2.txt" -cp out com.airtribe.meditrack.Main --loadData
java -Xlog:gc -cp out com.airtribe.meditrack.test.TestRunner
javap -c -p -cp out com.airtribe.meditrack.interfaces.Payable
javap -c -p -cp out com.airtribe.meditrack.entity.Bill
javap -v -cp out com.airtribe.meditrack.entity.Patient
java -cp out com.airtribe.meditrack.test.JitDemo
java -Xint -cp out com.airtribe.meditrack.test.JitDemo
java -XX:+PrintCompilation -cp out com.airtribe.meditrack.test.JitDemo
```

Timings depend on the machine and on what else is running, so your numbers will differ; the ratio between the two modes is what matters.
