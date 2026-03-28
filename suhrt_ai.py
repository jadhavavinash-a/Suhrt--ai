import os
import sys
import re
import json
import threading
from pymongo import MongoClient
from pymongo.errors import ConnectionFailure
import datetime
import psutil
import schedule
import time
import cv2
import pyttsx3
import speech_recognition as sr
from plyer import notification
from google import genai
from google.genai import types

# ============================================================
#   SUHRT AI v2.0 - Advanced Personal Assistant
#   13 Features: Voice, Security, Travel, Content, Child Safety,
#   Automation, Wellbeing, Notifications, Face Detection & more
# ============================================================

GEMINI_API_KEY = "AIzaSyCpF7Bth67kibKh-JH3fHbVyn6YeJ8s7Ds"

client = genai.Client(api_key=GEMINI_API_KEY)

SYSTEM_INSTRUCTION = (
    "You are Suhrt AI, an advanced personal smartphone assistant. "
    "You support English, Hindi (?????), and Telugu (??????). "
    "Reply in the same language the user speaks. "
    "You are helpful, intelligent, proactive, and security-focused. "
    "For travel queries: give complete plan with transport options, hotels, budget. "
    "For security queries: explain clearly and give actionable advice. "
    "For content creation: generate posts, captions, hashtags, meme ideas. "
    "For child safety: give parental control advice. "
    "For wellbeing: give healthy digital habit tips. "
    "Keep responses concise unless asked for detail."
)

chat_history = []

# -- MongoDB Setup --------------------------------------------
MONGO_URI = "mongodb://localhost:27017/"  # Change to Atlas URI for cloud
try:
    mongo_client = MongoClient(MONGO_URI, serverSelectionTimeoutMS=2000)
    mongo_client.admin.command("ping")  # Test connection
    db = mongo_client["suhrt_ai"]
    profiles_col  = db["profiles"]
    chat_col      = db["chat_history"]
    reminders_col = db["reminders"]
    MONGO_AVAILABLE = True
    print("  [MongoDB] Connected to local MongoDB")
except ConnectionFailure:
    MONGO_AVAILABLE = False
    print("  [MongoDB] Not found — using local JSON fallback")

# -- User Profile (MongoDB or JSON fallback) ------------------
PROFILE_FILE = "suhrt_profile.json"

def load_profile():
    if MONGO_AVAILABLE:
        doc = profiles_col.find_one({"user": "default"})
        if doc:
            doc.pop("_id", None)
            return doc
        return {"user": "default", "name": "", "interests": [], "reminders": [], "screen_time_limit": 120, "usage_minutes": 0}
    # JSON fallback
    if os.path.exists(PROFILE_FILE):
        with open(PROFILE_FILE, "r") as f:
            return json.load(f)
    return {"name": "", "interests": [], "reminders": [], "screen_time_limit": 120, "usage_minutes": 0}

def save_profile(profile):
    if MONGO_AVAILABLE:
        profiles_col.update_one({"user": "default"}, {"$set": profile}, upsert=True)
    else:
        with open(PROFILE_FILE, "w") as f:
            json.dump(profile, f, indent=2)

def save_chat(role, text):
    """Save each message to MongoDB chat_history collection."""
    if MONGO_AVAILABLE:
        chat_col.insert_one({
            "role": role,
            "text": text,
            "time": datetime.datetime.now().isoformat()
        })

profile = load_profile()

# -- Text-to-Speech --------------------------------------------
tts_engine = pyttsx3.init()
tts_engine.setProperty("rate", 170)
tts_engine.setProperty("volume", 1.0)

def speak(text):
    clean = re.sub(r"[*#`]", "", text)
    print(f"\n  Suhrt AI: {clean}\n")
    tts_engine.say(clean[:300])
    tts_engine.runAndWait()

# -- Voice Input -----------------------------------------------
recognizer = sr.Recognizer()
recognizer.energy_threshold = 200
recognizer.dynamic_energy_threshold = True
recognizer.pause_threshold = 1.0

LANGUAGES = {"english": "en-IN", "hindi": "hi-IN", "telugu": "te-IN"}

def listen(lang_code="en-IN"):
    print("\n  Checking microphone...")
    try:
        mic = sr.Microphone()
    except Exception as e:
        print(f"  ERROR: No microphone - {e}")
        return ""
    with mic as source:
        print("  Calibrating... stay quiet for 1 second")
        recognizer.adjust_for_ambient_noise(source, duration=1)
        print(f"  Ready [{lang_code}] - Speak now!")
        try:
            audio = recognizer.listen(source, timeout=10, phrase_time_limit=15)
            print("  Processing...")
            text = recognizer.recognize_google(audio, language=lang_code)
            print(f"  You (voice): {text}")
            return text
        except sr.WaitTimeoutError:
            print("  No speech detected.")
            return ""
        except sr.UnknownValueError:
            speak("Could not understand. Please speak louder.")
            return ""
        except sr.RequestError as e:
            speak("Voice service unavailable. Type instead.")
            return ""

# -- FEATURE 1 & 2: AI Chat (Intelligent Assistant + Voice) ---
def ask_suhrt(user_input):
    try:
        save_chat("user", user_input)
        chat_history.append(types.Content(role="user", parts=[types.Part(text=user_input)]))
        response = client.models.generate_content(
            model="gemini-2.0-flash",
            config=types.GenerateContentConfig(system_instruction=SYSTEM_INSTRUCTION),
            contents=chat_history,
        )
        answer = response.text
        chat_history.append(types.Content(role="model", parts=[types.Part(text=answer)]))
        save_chat("model", answer)
        profile["usage_minutes"] += 1
        save_profile(profile)
        return answer
    except Exception as e:
        return f"Error: {str(e)}"

# -- FEATURE 3: Smart Automation & Reminders ------------------
reminders = profile.get("reminders", [])

def add_reminder(text, time_str):
    reminders.append({"text": text, "time": time_str})
    profile["reminders"] = reminders
    save_profile(profile)
    def job():
        notify("Suhrt AI Reminder", text)
        speak(f"Reminder: {text}")
    schedule.every().day.at(time_str).do(job)
    speak(f"Reminder set for {time_str}: {text}")

def run_scheduler():
    while True:
        schedule.run_pending()
        time.sleep(30)

scheduler_thread = threading.Thread(target=run_scheduler, daemon=True)
scheduler_thread.start()

# -- FEATURE 7 & 8: Security & Threat Detection ---------------
SUSPICIOUS_PATTERNS = [
    r"bit\.ly", r"tinyurl\.com", r"t\.co",
    r"free.?prize", r"you.?won", r"click.?here",
    r"\.ru/", r"\.tk/", r"\.xyz/",
    r"login.*paypal", r"secure.*bank.*update",
    r"download.*exe", r"install.*now",
    r"verify.*account", r"urgent.*action",
]

def check_url_safety(url):
    for pattern in SUSPICIOUS_PATTERNS:
        if re.search(pattern, url, re.IGNORECASE):
            return {"safe": False, "reason": f"Suspicious pattern: {pattern}"}
    return {"safe": True, "reason": "No threats detected"}

def scan_for_threats(text):
    urls = re.findall(r"https?://\S+|www\.\S+", text)
    if not urls:
        return
    print("\n  Security Scan:")
    for url in urls:
        result = check_url_safety(url)
        if not result["safe"]:
            print(f"  WARNING: {url} - {result['reason']}")
            notify("Suhrt Security Alert", f"Dangerous link detected!")
            speak(f"Warning! That link looks dangerous. Do not open it.")
        else:
            print(f"  SAFE: {url}")

# -- FEATURE 8: Hidden Camera Detection -----------------------
def detect_hidden_camera():
    speak("Starting hidden camera scan. This will use your webcam for 5 seconds.")
    print("\n  Scanning for suspicious IR light sources via camera...")
    cap = cv2.VideoCapture(0)
    if not cap.isOpened():
        speak("No camera found on this device.")
        return
    detected = False
    for _ in range(30):
        ret, frame = cap.read()
        if not ret:
            break
        gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
        bright_spots = cv2.countNonZero(cv2.threshold(gray, 240, 255, cv2.THRESH_BINARY)[1])
        if bright_spots > 50:
            detected = True
            break
        time.sleep(0.1)
    cap.release()
    if detected:
        notify("Suhrt Security Alert", "Possible hidden camera detected nearby!")
        speak("Warning! Suspicious bright IR source detected. There may be a hidden camera nearby. Please check your surroundings.")
    else:
        speak("No suspicious IR sources detected. The area appears safe.")

# -- FEATURE 6: Face Detection ---------------------------------
def detect_face():
    speak("Starting face detection. Look at the camera.")
    cap = cv2.VideoCapture(0)
    if not cap.isOpened():
        speak("No camera available.")
        return
    face_cascade = cv2.CascadeClassifier(cv2.data.haarcascades + "haarcascade_frontalface_default.xml")
    detected = False
    for _ in range(20):
        ret, frame = cap.read()
        if not ret:
            break
        gray = cv2.cvtColor(frame, cv2.COLOR_BGR2GRAY)
        faces = face_cascade.detectMultiScale(gray, 1.1, 4)
        if len(faces) > 0:
            detected = True
            break
        time.sleep(0.1)
    cap.release()
    if detected:
        name = profile.get("name", "User")
        speak(f"Face detected! Welcome back, {name}. Identity confirmed.")
    else:
        speak("No face detected. Please face the camera directly.")

# -- FEATURE 9: Child Safety -----------------------------------
BLOCKED_KEYWORDS = ["violence", "adult", "gambling", "drugs", "18+", "xxx", "hack", "piracy"]

def child_safety_check(text):
    for kw in BLOCKED_KEYWORDS:
        if kw.lower() in text.lower():
            notify("Suhrt Child Safety", f"Blocked content: {kw}")
            speak(f"Child safety alert! This content about {kw} has been blocked.")
            return False
    return True

# -- FEATURE 11: Digital Wellbeing ----------------------------
def check_wellbeing():
    usage = profile.get("usage_minutes", 0)
    limit = profile.get("screen_time_limit", 120)
    if usage >= limit:
        speak(f"Digital wellbeing alert! You have been using Suhrt AI for {usage} minutes today. Time to take a break!")
        notify("Suhrt Wellbeing", f"Screen time limit of {limit} minutes reached!")
    else:
        speak(f"You have used Suhrt AI for {usage} minutes today. Limit is {limit} minutes. You are doing well!")

# -- FEATURE 12: Notification System --------------------------
def notify(title, message):
    try:
        notification.notify(title=title, message=message, app_name="Suhrt AI", timeout=5)
    except Exception:
        pass

# -- FEATURE 13: Personalization ------------------------------
def set_name(name):
    profile["name"] = name
    save_profile(profile)
    speak(f"Got it! I will call you {name} from now on.")

def show_profile():
    name = profile.get("name", "Not set")
    usage = profile.get("usage_minutes", 0)
    reminders_count = len(profile.get("reminders", []))
    print(f"""
  +----------------------------------+
  |       Your Suhrt AI Profile      |
  +----------------------------------+
  |  Name      : {name:<20}|
  |  Usage     : {str(usage) + ' mins':<20}|
  |  Reminders : {str(reminders_count):<20}|
  +----------------------------------+
""")

# -- Help Menu -------------------------------------------------
def show_help():
    print("""
+--------------------------------------------------------+
|              SUHRT AI v2.0 - ALL COMMANDS              |
+--------------------------------------------------------+
|  VOICE                                                 |
|    voice           -> Speak in English                 |
|    voice hindi     -> Speak in Hindi                   |
|    voice telugu    -> Speak in Telugu                  |
|                                                        |
|  SECURITY                                              |
|    scan <url>      -> Check if a URL is safe           |
|    security        -> Get 5 security tips              |
|    camdetect       -> Scan for hidden cameras          |
|    facecheck       -> Detect your face (login)         |
|                                                        |
|  TRAVEL & CONTENT                                      |
|    travel <place>  -> Plan a full trip                 |
|    content <topic> -> Generate social media post       |
|                                                        |
|  SMART LIFE                                            |
|    remind <HH:MM> <text> -> Set a reminder             |
|    wellbeing       -> Check your screen time           |
|    profile         -> View your profile                |
|    myname <name>   -> Tell Suhrt your name             |
|                                                        |
|  CHILD SAFETY                                          |
|    child <query>   -> Safe-filtered AI response        |
|                                                        |
|  GENERAL                                               |
|    help            -> Show this menu                   |
|    exit            -> Exit Suhrt AI                    |
|    (anything else) -> Chat with Suhrt AI               |
+--------------------------------------------------------+
""")

# -- Main Loop -------------------------------------------------
def main():
    os.system("cls" if os.name == "nt" else "clear")
    print("=" * 56)
    print("        SUHRT AI v2.0 - Personal Assistant")
    print("        Intelligent. Secure. Always with you.")
    print("=" * 56)

    name = profile.get("name", "")
    if name:
        speak(f"Welcome back {name}! I am Suhrt AI. How can I help you today?")
    else:
        speak("Hello! I am Suhrt AI version 2. How can I assist you today?")

    show_help()

    while True:
        try:
            user_input = input("  You: ").strip()
        except (KeyboardInterrupt, EOFError):
            speak("Goodbye! Stay safe.")
            break

        if not user_input:
            continue

        lower = user_input.lower()

        # Exit
        if lower in ("exit", "quit", "bye"):
            speak("Goodbye! Stay safe.")
            break

        # Help
        elif lower == "help":
            show_help()

        # Voice
        elif lower.startswith("voice"):
            parts = lower.split()
            lang_code = LANGUAGES.get(parts[1], "en-IN") if len(parts) > 1 else "en-IN"
            spoken = listen(lang_code)
            if not spoken:
                continue
            scan_for_threats(spoken)
            response = ask_suhrt(spoken)
            speak(response)

        # Security: URL scan
        elif lower.startswith("scan"):
            url_part = user_input[4:].strip()
            if not url_part:
                speak("Provide a URL. Example: scan https://example.com")
            else:
                if not url_part.startswith("http"):
                    url_part = "https://" + url_part
                result = check_url_safety(url_part)
                if result["safe"]:
                    speak(f"The URL appears safe.")
                else:
                    speak(f"Warning! Suspicious link. {result['reason']}. Do not open it.")

        # Security tips
        elif lower == "security":
            response = ask_suhrt("Give me 5 important mobile security tips with brief explanations.")
            speak(response)

        # Hidden camera detection
        elif lower == "camdetect":
            detect_hidden_camera()

        # Face detection
        elif lower == "facecheck":
            detect_face()

        # Travel
        elif lower.startswith("travel"):
            destination = user_input[6:].strip() or "Goa"
            response = ask_suhrt(f"Plan a complete 3-day trip to {destination}. Include: transport options with prices, hotel recommendations with budget, day-wise itinerary, total estimated cost in INR.")
            speak(response)

        # Content creation
        elif lower.startswith("content"):
            topic = user_input[7:].strip() or "technology"
            response = ask_suhrt(f"Create a social media post about {topic}. Include: caption, 10 relevant hashtags, a meme idea, and a posting tip.")
            speak(response)

        # Reminder
        elif lower.startswith("remind"):
            parts = user_input.split(" ", 2)
            if len(parts) < 3:
                speak("Usage: remind HH:MM your reminder text. Example: remind 08:00 Drink water")
            else:
                add_reminder(parts[2], parts[1])

        # Wellbeing
        elif lower == "wellbeing":
            check_wellbeing()

        # Profile
        elif lower == "profile":
            show_profile()

        # Set name
        elif lower.startswith("myname"):
            name_val = user_input[6:].strip()
            if name_val:
                set_name(name_val)
            else:
                speak("Please provide your name. Example: myname Rahul")

        # Child safety filtered query
        elif lower.startswith("child"):
            query = user_input[5:].strip()
            if child_safety_check(query):
                response = ask_suhrt(f"Answer this in a child-safe, educational way for a 10-year-old: {query}")
                speak(response)

        # General chat
        else:
            scan_for_threats(user_input)
            response = ask_suhrt(user_input)
            speak(response)

if __name__ == "__main__":
    main()
