# Viewer Components of the MelodyMatrix Application

This project contains the Stage components that are used by the MelodyMatrix application to visualize music. It's a
JavaFX/Kotlin/Maven project as that is also what is used for the MelodyMatrix application itself. More information and a
video are available on [https://melodymatrix.rocks/sources](https://melodymatrix.rocks/sources).

![The MelodyMatrix application showing the piano with visual effects](docs/melodymatrix.png)

What this project contains:

* Views
* Simple simulator to send MidiData

What this project doesn't contain:

* MIDI communication
* Loading, saving and storing recordings
* All the other tools (to be) included in MelodyMatrix

## Views

| | |
|:---:|:---:|
| **Piano with visual effects**<br>![Piano with visual effects](docs/views/piano-effects.jpg) | **Piano (simple)**<br>![Piano (simple)](docs/views/piano-simple.jpg) |
| **Guitar**<br>![Guitar](docs/views/guitar.jpg) | **Drum**<br>![Drum](docs/views/drum.jpg) |
| **Chords**<br>![Chords](docs/views/chords.jpg) | **Chord relationship**<br>![Chord relationship](docs/views/chord-relations.jpg) |
| **Circle of Fifths**<br>![Circle of Fifths](docs/views/circle-of-fifths.jpg) | **Treble and bass clef staff**<br>![Treble and bass clef staff](docs/views/learn-strip.jpg) |
| **Sheet music: page**<br>![Sheet music: page](docs/views/sheetmusic.jpg) | **Sheet music: scrolling**<br>![Sheet music: scrolling](docs/views/staff.jpg) |
| **Sheet music: 3D fly-over**<br>![Sheet music: 3D fly-over](docs/views/flyover.jpg) | **Audio spectrum + MIDI**<br>![Audio spectrum + MIDI](docs/views/audio-spectrum-midi.jpg) |
| **Mood colors**<br>![Mood colors](docs/views/mood-color.jpg) | **Color patterns**<br>![Color patterns](docs/views/color-patterns.jpg) |
| **Charts of the note distribution**<br>![Charts of the note distribution](docs/views/charts.jpg) | **LED strip**<br>![LED strip](docs/views/led-strip.jpg) |
| **MIDI inspector**<br>![MIDI inspector](docs/views/midi.jpg) | **MIDI activity**<br>![MIDI activity](docs/views/midi-activity.jpg) |

## Requirements

* JDK 27 or newer
* Maven

## Project structure

This repository is a small multi-module Maven build that needs nothing else from MelodyMatrix:

| Module | Artifact | Contents |
|---|---|---|
| `model/` | `viewers-model` | Notes, chords, chord detection rules and the events the views receive (`MmxEvent`, `MidiDataEvent`, `PlayEvent`, `ChordEvent`, ...). Plain Kotlin, no JavaFX. |
| `views/` | `viewers` | The JavaFX views (piano, guitar, drum, staff, sheet music, chord views, charts, LED strip, ...) and the i18n runtime. |
| `demo/` | `viewers-demo` | A test application that feeds the views with simulated MIDI and audio. |

The MelodyMatrix application uses `viewers-model` in its engine and `viewers` in its user interface.

## Guidelines

### How to run the viewers test application

* Clone the repository
* Open the cloned directory in IntelliJIDEA
* Import as Maven project
* In your IDE create a Maven run configuration for `javafx:run` in the root directory; it builds
  `model` and `views` and starts the demo application (`demo/.../TestLauncher.kt`)

![](docs/run-configuration.png)

### Testing a viewer

* Once the application has started, select one of the included test events in the right column
  ![](docs/testapplication.png)
* You can adjust the speed of the "played" notes
* Select one or more of the views to see the effect, for example the charts:
  ![](docs/views/charts.jpg)

### Add an extra view

* Create a new directory in `views/src/main/kotlin/be/codewriter/melodymatrix/view/view`
* Add a class in that new directory `YourView.kt`
* Make sure it implements `MmxView()`
* Look at one of the existing views how to add components
* The handling of the notes that are played, needs to be implemented in an override:

```java
override fun

onEvent(event:MmxEvent) {
    when(event.type) {
        MmxEventType.MIDI ->{
            val midiDataEvent = event as ? MidiDataEvent ? : return
            // Do something with the midi event
        }

        MmxEventType.PLAY ->{
            // And/or use the play event
        }

        MmxEventType.CHORD ->{
            // And/or use the chord event
        }
    }
}
```

* Add a button to open the new view in `stageOptions` of `demo/.../view/demo/TestView.kt`
* Run the application and test your new view

## Run with Maven

Default step-by-step to run this project on a Linux / Raspberry Pi system:

```shell
# Install SDKMAN 
$ curl -s "https://get.sdkman.io" | bash

# Open new terminal or 
$ source "$HOME/.sdkman/bin/sdkman-init.sh"

# Instal JDK with JFX 
$ sdk install java 27.0.0.fx-zulu
# When needed, set as default
$ sdk default java 27.0.0.fx-zulu

# Install Maven
$ sdk install maven

# Check versions
$ mvn -version
$ java -version

# Get the sources
$ git clone https://github.com/codewriterbv/melodymatrix-app-views.git
$ cd melodymatrix-app-views

# Start the demo application (builds model and views first)
$ mvn javafx:run

# Run all tests
$ mvn test

# Build without compiling and running the tests
$ mvn package -Dmaven.test.skip=true
```