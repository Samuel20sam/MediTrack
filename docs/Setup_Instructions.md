# Setup Instructions

How to install Java, get MediTrack, compile it, run it and run its tests. MediTrack uses only the JDK: no build tool, no library, no database.

## Contents

- [1. What you need](#1-what-you-need)
- [2. Install the JDK](#2-install-the-jdk)
- [3. Set JAVA_HOME and PATH](#3-set-java_home-and-path)
- [4. Check the installation](#4-check-the-installation)
- [5. Get the code](#5-get-the-code)
- [6. Compile](#6-compile)
- [7. Run the tests](#7-run-the-tests)
- [8. Run MediTrack](#8-run-meditrack)
- [9. Open it in an IDE](#9-open-it-in-an-ide)
- [10. Generate the JavaDoc (optional)](#10-generate-the-javadoc-optional)
- [11. Troubleshooting](#11-troubleshooting)

## 1. What you need

| Item | Version | Why |
|---|---|---|
| JDK (Java Development Kit) | 17 or newer | `javac` compiles the code, `java` runs it. The code is compiled with `--release 17`, so it runs on Java 17, 21 and later. |
| Git | any recent version | to clone the repository |
| A terminal | PowerShell, Command Prompt, or Bash | to run the commands below |

It was built and tested with **Eclipse Temurin 21.0.13** (an OpenJDK build) on Windows 11.

> **JDK or JRE?** The **JRE** (Java Runtime Environment) contains the JVM and the standard library, which is enough to *run* a compiled program. The **JDK** contains the JRE plus the development tools (`javac`, `javap`, `javadoc`, `jar`, and others). You need the JDK to compile MediTrack. Since Java 11 the JDK is the normal download; a separate JRE is rarely installed.

## 2. Install the JDK

Pick one way for your operating system.

**Windows (winget)**

```powershell
winget install EclipseAdoptium.Temurin.21.JDK
```

Or download the `.msi` installer from [adoptium.net](https://adoptium.net/), run it, and tick **Set JAVA_HOME variable** and **Add to PATH** on the "Custom Setup" page.

**macOS (Homebrew)**

```bash
brew install --cask temurin@21
```

**Ubuntu / Debian**

```bash
sudo apt update
sudo apt install openjdk-21-jdk
```

## 3. Set JAVA_HOME and PATH

The installers above usually do this for you. Check with step 4 first, and only set them by hand if `java -version` is not found or shows an older version.

**Windows** (PowerShell, for the current user; open a new terminal afterwards)

```powershell
[Environment]::SetEnvironmentVariable("JAVA_HOME", "C:\Program Files\Eclipse Adoptium\jdk-21.0.13.10002-hotspot", "User")
[Environment]::SetEnvironmentVariable("Path", "$([Environment]::GetEnvironmentVariable('Path','User'));%JAVA_HOME%\bin", "User")
```

You can do the same through *Settings > System > About > Advanced system settings > Environment Variables*. Change the folder to the one your installer created.

**macOS** (add to `~/.zshrc`)

```bash
export JAVA_HOME=$(/usr/libexec/java_home -v 21)
export PATH="$JAVA_HOME/bin:$PATH"
```

**Linux** (add to `~/.bashrc`)

```bash
export JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64
export PATH="$JAVA_HOME/bin:$PATH"
```

## 4. Check the installation

```powershell
java -version
javac -version
$env:JAVA_HOME
(Get-Command java).Source
```

On macOS or Linux use `echo $JAVA_HOME` and `which java` for the last two.

Both `java` and `javac` must print a version of 17 or newer, and `java` must come from the JDK folder in `JAVA_HOME`:

![java -version, javac -version and JAVA_HOME in PowerShell](images/01-java-version.png)

"mixed mode" in the `java -version` output means the JVM both interprets bytecode and compiles hot code with the JIT compiler; "sharing" means it uses Class Data Sharing to start faster. Both are explained in [JVM_Report.md](JVM_Report.md).

## 5. Get the code

```powershell
git clone https://github.com/Samuel20sam/MediTrack.git
cd MediTrack
```

All the commands below are run from this folder, the one that contains `src` and `data`.

## 6. Compile

The sources are in `src/main/java`. These commands compile every `.java` file into an `out` folder. `--release 17` produces class files that run on Java 17 and later, even when you compile with a newer JDK.

**PowerShell**

```powershell
javac --release 17 -d out (Get-ChildItem -Recurse src -Filter *.java).FullName
```

**Command Prompt**

```bat
dir /s /b src\*.java > sources.txt
javac --release 17 -d out @sources.txt
```

**Bash (macOS, Linux, Git Bash)**

```bash
javac --release 17 -d out $(find src -name "*.java")
```

A successful compile prints nothing. `out` then holds 67 `.class` files (52 source files, plus nested classes, records and the anonymous `TimerTask`). To see every compiler warning, add `-Xlint:all`; the project compiles with no warnings.

## 7. Run the tests

```powershell
java -cp out com.airtribe.meditrack.test.TestRunner
```

`TestRunner` is a manual test runner written for this project (no JUnit). It prints `PASS` or `FAIL` for each of its 238 checks, then a summary. The exit code is 0 when everything passes and 1 otherwise. The tests fix "now" at Tuesday 1 December 2026 08:00, so they give the same result on any day, and they write files only to a temporary folder that they delete.

![compiling and running TestRunner](images/02-compile-and-test.png)

## 8. Run MediTrack

```powershell
java -cp out com.airtribe.meditrack.Main --loadData
```

`--loadData` loads the sample clinic from the `data` folder (8 doctors, 6 patients, 8 appointments, 3 bills). Without it, MediTrack starts empty and you can add data from the menu or load it later with option 7.

![MediTrack started with --loadData](images/03-run-main.png)

The reminder line appears because a confirmed appointment in the sample data starts within 24 hours of when the screenshot was taken. On another day you will see different reminders, or none.

All options:

| Option | Effect |
|---|---|
| `--loadData` | Load `data/*.csv` at start-up. |
| `--echo-input` | Print every answer after its question. Useful when answers are piped in from a file, so the output reads like a session. |
| `--help` | Print the usage and exit. |
| `-Dmeditrack.dataDir=<folder>` | (JVM option, before `-cp`) Use another data folder. Default: `data`, relative to the current folder. |
| `-Dmeditrack.clinicName=<name>` | (JVM option) Name shown in the banner. |

Example with JVM options: `java -Dmeditrack.dataDir=backup -cp out com.airtribe.meditrack.Main --loadData`.

To run a scripted session, pipe the answers in, one per line:

```powershell
"8`n0`nn" | java -cp out com.airtribe.meditrack.Main --echo-input
```

That runs the Java concepts demo (option 8), exits (0) and answers "n" to "save before exiting?".

## 9. Open it in an IDE

**IntelliJ IDEA**

1. *File > Open* and choose the `MediTrack` folder.
2. Right-click `src/main/java` and choose *Mark Directory as > Sources Root*.
3. *File > Project Structure > Project*: set the SDK to your JDK 17 or 21 and the language level to 17.
4. Open `com.airtribe.meditrack.Main` and click the green run arrow. To pass `--loadData`, edit the run configuration and put it in *Program arguments*.
5. Make sure the run configuration's *Working directory* is the `MediTrack` folder, so `data/` is found.

**VS Code**: install the *Extension Pack for Java*, open the folder, and use *Run* above `main` in `Main.java`. The extension detects `src/main/java` automatically.

## 10. Generate the JavaDoc (optional)

The generated HTML is already in [`docs/javadoc`](javadoc/index.html). To build it again:

```powershell
javadoc -d docs/javadoc -sourcepath src/main/java -subpackages com.airtribe.meditrack --release 17 -encoding UTF-8 -docencoding UTF-8 -charset UTF-8 "-Xdoclint:all,-missing" -quiet
```

Open `docs/javadoc/index.html` in a browser.

## 11. Troubleshooting

| Problem | Cause and fix |
|---|---|
| `'java' is not recognized` / `command not found` | The JDK's `bin` folder is not on `PATH`. Do step 3 and open a **new** terminal. |
| `java -version` shows 1.8 or 11 | An older Java comes first on `PATH`. Put `%JAVA_HOME%\bin` before it, or uninstall the old one. |
| `error: invalid target release: 17` | `javac` is older than 17. Install JDK 17+ and check `javac -version`. |
| `UnsupportedClassVersionError ... class file version 61.0` | Compiled for Java 17 but run with an older `java`. Run with Java 17+. |
| `Error: Could not find or load main class com.airtribe.meditrack.Main` | Run from the project folder, compile first, and use `-cp out`. |
| `File error: ...data: data folder not found` | `--loadData` was used outside the project folder. `cd` into `MediTrack`, or pass `-Dmeditrack.dataDir=<full path to data>`. |