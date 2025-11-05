# Sales Call Recorder

A simple Android application to record sales calls, manage call logs, and upload recordings to the cloud. This app is designed to help sales professionals keep track of their conversations with clients.

## Features

*   Automatic call recording for incoming and outgoing calls.
*   Select which SIM to record calls from (or record all).
*   View a list of recent call logs.
*   Play back recorded calls.
*   Recordings are automatically uploaded to Firebase Storage.
*   User authentication and session management.

## How it Works

The application uses a combination of Android components to achieve its functionality:

*   **Call Detection**: An `AccessibilityService` and `BroadcastReceiver` (`CallReceiver`) are used to detect the start and end of calls.
*   **Recording**: A `Service` (`RecordingService`) handles the audio recording in the background.
*   **Local Storage**: Call log metadata (like phone number, duration, and file path) is stored locally using a Room database.
*   **Cloud Upload**: After a call is recorded, the audio file is uploaded to Firebase Cloud Storage. The public URL of the recording is then saved in the local database.
*   **User Interface**: The main screen displays a list of call logs. Users can set a SIM preference for which calls to record.

## Screenshots

### Home Page
![Home Page](Images/Home%20Page.png)

### SIM Selection
![SIM Selection](Images/Sim%20Selection.png)

## Technologies Used

*   Kotlin
*   Android SDK
*   Room Persistence Library
*   Firebase Cloud Storage
*   Kotlin Coroutines
*   AndroidX Libraries (AppCompat, RecyclerView, Lifecycle)
