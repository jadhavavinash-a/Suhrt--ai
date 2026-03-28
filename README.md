# Suhrt AI

An advanced AI-powered personal assistant with 13 features — built in Python (prototype) and Android Java (app).

## Features
- Voice Assistant (English, Hindi, Telugu)
- AI Chat via Gemini 2.0 Flash
- URL Threat Detection & Security Scan
- Hidden Camera Detection (OpenCV)
- Face Detection Login
- Child Safety Filter
- Travel Planner
- Social Media Content Creator
- Smart Reminders
- Wellbeing & Screen Time Tracker
- Desktop Notifications
- User Profile (personalization)
- Multi-language Support

## Python Prototype

### Requirements
```
pip install google-genai pyttsx3 SpeechRecognition pyaudio opencv-python schedule psutil plyer pillow
```

### Run
```
python suhrt_ai.py
```

## Android App
Open the `SuhrtAI/` folder in **Android Studio**, sync Gradle, and run on your device.

## API Key
Get a free Gemini API key from [aistudio.google.com](https://aistudio.google.com/app/apikey) and set it in `suhrt_ai.py`:
```python
GEMINI_API_KEY = "your_key_here"
```

## Developer
**Avinash Jadhav**
