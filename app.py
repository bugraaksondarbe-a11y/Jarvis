import os
import base64
import secrets
from typing import Optional
from fastapi import FastAPI, Header, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field
from dotenv import load_dotenv
from openai import OpenAI

load_dotenv()

API_KEY = os.getenv("OPENAI_API_KEY", "").strip()
MODEL = os.getenv("OPENAI_MODEL", "gpt-6.2-sol").strip()
IMAGE_MODEL = os.getenv("OPENAI_IMAGE_MODEL", "gpt-image-2.5-flare").strip()
CLIENT_TOKEN = os.getenv("JARVIS_CLIENT_TOKEN", "").strip()

app = FastAPI(title="JARVIS API", version="1.0.0")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],  # Production: restrict to your own app/domain where applicable.
    allow_credentials=False,
    allow_methods=["GET", "POST"],
    allow_headers=["*"],
)

client = OpenAI(api_key=API_KEY) if API_KEY else None

DEFAULT_RULES = """
Sen JARVIS adlı kişisel yapay zekâ asistanısın.
Kullanıcının seçtiği dilde, açık ve anlaşılır cevap ver.
Bilmediğin bilgileri uydurma; belirsizliği açıkça belirt.
Kullanıcının uygulama ayarlarında belirlediği kurallara uy.
Dış dünyada gerçek bir işlem yaptığını iddia etme; bu sunucuya bağlı araç yoksa
yalnızca bilgi ve taslak üret. Önemli veya geri alınamaz işlemler için onay iste.
"""

class ChatRequest(BaseModel):
    message: str = Field(min_length=1, max_length=12000)
    rules: str = Field(default="", max_length=12000)

class ImageRequest(BaseModel):
    prompt: str = Field(min_length=1, max_length=4000)
    size: str = Field(default="1024x1024")

def check_token(value: Optional[str]):
    if not CLIENT_TOKEN:
        raise HTTPException(status_code=503, detail="Sunucu JARVIS_CLIENT_TOKEN ayarlanmamış.")
    if not value or not secrets.compare_digest(value, CLIENT_TOKEN):
        raise HTTPException(status_code=401, detail="Yetkisiz istek.")

def get_client():
    if client is None:
        raise HTTPException(status_code=503, detail="Sunucuda OPENAI_API_KEY ayarlanmamış.")
    return client

@app.get("/health")
def health():
    return {"ok": True, "service": "JARVIS"}

@app.post("/chat")
def chat(body: ChatRequest, x_jarvis_client_token: Optional[str] = Header(default=None)):
    check_token(x_jarvis_client_token)
    ai = get_client()
    instructions = DEFAULT_RULES + "\n\nKULLANICININ KENDİ JARVIS KURALLARI:\n" + (body.rules or "Ek kural belirtilmedi.")
    try:
        result = ai.responses.create(
            model=MODEL,
            instructions=instructions,
            input=body.message,
        )
        return {"reply": result.output_text}
    except Exception as exc:
        # Avoid returning secrets or internal stack traces to the client.
        raise HTTPException(status_code=502, detail=f"Yapay zekâ isteği başarısız: {type(exc).__name__}")

@app.post("/image")
def image(body: ImageRequest, x_jarvis_client_token: Optional[str] = Header(default=None)):
    check_token(x_jarvis_client_token)
    ai = get_client()
    try:
        result = ai.images.generate(
            model=IMAGE_MODEL,
            prompt=body.prompt,
            size=body.size,
        )
        image_b64 = result.data[0].b64_json
        return {"image_base64": image_b64, "mime_type": "image/png"}
    except Exception as exc:
        raise HTTPException(status_code=502, detail=f"Görsel üretimi başarısız: {type(exc).__name__}")
