# Mon SER — Ярианаас сэтгэл хөдлөл таних систем

Монгол ярианы аудио файлыг шинжилж 4 сэтгэл хөдлөлийн магадлалыг харуулна:
**Энгийн тайван, Уур уцаартай, Гунигтай урам хугарсан, Баяр баясгалантай**.
Загвар: Whisper-small encoder (хөлдөөсөн) + логистик регресс (LR-Whisper, AR soft).

- **Шинжлэх** таб: файл оруулах → ерөнхий үр дүн → timeline (10 сек тутмын цонх, итгэл < 40% бол "Тодорхойгүй"),
  2 минутын хуудаслалт, 2 минут тутмын дүн, сонгосон хэсгийг сонсох → CSV / JSON татах
- **API** таб: endpoint-ийн баримт бичиг, curl / Python / JS жишээ
- **Sidebar**: загварын мэдээлэл, чадамж, хурд

```
app/              Next.js хуудас
components/ser/   SerApp, InputPanel, HomeIntro, ResultPanel, TimelineView, ModelSidebar, ApiDocs, EmotionBars
lib/emotions.ts   4 ангийн нэр, өнгө
lib/api.ts        API-ийн гэрээ + mock горим (WINDOW_S = 10, LOW_CONF = 0.4)
lib/waveform.ts   Аудионы долгионыг хөтөч дээр тооцоолно
lib/export.ts     CSV / JSON татах
backend/          FastAPI + model/model_whisper_v1.npz
```

## Ажиллуулах (хоёр терминал)

Шаардлага: Python 3.10+, Node.js 18+ (`.nvmrc`), MP3/M4A уншихад ffmpeg.

**1-р терминал — Backend**
```bash
cd backend
python -m venv .venv
.venv\Scripts\activate              # macOS/Linux: source .venv/bin/activate
pip install -r requirements.txt
uvicorn main:app --port 8000
```
Эхний удаа `openai/whisper-small` (~1 GB) татна. Шалгах: http://127.0.0.1:8000/health → `"mock": false`.

**2-р терминал — Frontend** (энэ README байгаа хавтсанд)
```bash
npm install
npm run dev
```
Хөтөч: http://localhost:3000

Backend өөр хаягт байвал `.env.local` файлд: `NEXT_PUBLIC_API_URL=http://хаяг:8000`

## Mock горим
Backend асаагүй эсвэл загварын файл байхгүй үед интерфэйс жишээ утгаар ажиллаж, хуудсан дээр **«Жишээ горим»** гэж харуулна.

## API
| Method | Path | Тайлбар |
|---|---|---|
| POST | `/v1/analyze` | `file` (multipart) → `{duration, overall, windows[], window_s, segments[], timing, model}` |
| GET | `/v1/model` | Загварын мэдээлэл (npz-ийн `meta`-аас) |
| GET | `/health` | Төлөв |

`windows` = 10 сек тутмын таамаглал (`start, end, label, confidence, probs`); `segments` = 2 минут тутмын дүн.
