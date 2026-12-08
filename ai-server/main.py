from fastapi import FastAPI
from pydantic import BaseModel

app = FastAPI()


class ChecklistItem(BaseModel):
    key: str
    name: str
    category: str
    observation: str | None


class AnalyzeRequest(BaseModel):
    checklist: list[ChecklistItem]
    memo: str


@app.post("/ai/analyze")
def analyze(request: AnalyzeRequest):
    return {
        "items": [
            {
                "key": item.key,
                "aiScore": None,
                "evidenceQuote": None,
                "evidenceType": None,
                "note": "분석 연동 전 테스트 응답",
                "mismatch": False,
            }
            for item in request.checklist
        ],
        "tips": [],
    }