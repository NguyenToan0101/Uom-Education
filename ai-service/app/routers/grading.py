"""POST /grading/essay – GỢI Ý điểm câu trả lời ngắn / tự luận theo hướng dẫn chấm. Giáo viên chốt điểm."""
from __future__ import annotations

from typing import Any, Literal

from fastapi import APIRouter, Depends
from pydantic import BaseModel, Field

from app.deps import generation, require_service_token
from app.generation import GenerationService
from app.prompts import registry

router = APIRouter(prefix="/grading", tags=["grading"], dependencies=[Depends(require_service_token)])


class RubricIn(BaseModel):
    criterion: str = Field(max_length=300)
    points: float = Field(gt=0, le=10)
    guidance: str | None = Field(default=None, max_length=1000)


class EssayRequest(BaseModel):
    school_id: str = Field(max_length=64)
    subject_name: str = Field(max_length=100)
    grade_level: int = Field(ge=1, le=5)
    stem: str = Field(max_length=3000)
    sample_answer: str | None = Field(default=None, max_length=3000)
    rubric: list[RubricIn] = Field(min_length=1, max_length=10)
    #: Bài làm đã ẩn danh (backend không gửi tên/mã học sinh).
    student_answer: str = Field(max_length=5000)


class CriterionScore(BaseModel):
    criterion: str
    score: float
    max_points: float
    comment: str


class EssayResponse(BaseModel):
    criteria: list[CriterionScore]
    total: float
    max_total: float
    feedback_for_student: str
    confidence: Literal["high", "low"]
    template: str
    model: str


def _round_quarter(x: float) -> float:
    return round(x * 4) / 4


def make_validator(rubric: list[RubricIn]):
    names = [r.criterion for r in rubric]

    def check(data: dict[str, Any]) -> list[str]:
        got = [c["criterion"] for c in data["criteria"]]
        errors = []
        if sorted(got) != sorted(names):
            errors.append(f"criteria phải gồm đúng các tiêu chí: {names}")
        for c in data["criteria"]:
            limit = next((r.points for r in rubric if r.criterion == c["criterion"]), None)
            if limit is not None and not (0 <= c["score"] <= limit):
                errors.append(f"Điểm tiêu chí '{c['criterion']}' phải trong [0, {limit}]")
        return errors
    return check


@router.post("/essay", response_model=EssayResponse)
async def grade_essay(req: EssayRequest, gen: GenerationService = Depends(generation)) -> EssayResponse:
    template = registry.load("essay_grading")
    variables = req.model_dump(exclude={"school_id"})
    variables["rubric"] = [r.model_dump() for r in req.rubric]
    if not req.student_answer.strip():
        # Bài bỏ trống: không cần gọi AI.
        return EssayResponse(criteria=[CriterionScore(criterion=r.criterion, score=0, max_points=r.points,
                                                      comment="Học sinh chưa làm") for r in req.rubric],
                             total=0, max_total=sum(r.points for r in req.rubric),
                             feedback_for_student="Con chưa trả lời câu này, con thử làm lại nhé!", confidence="high",
                             template=template.ref, model="none")
    outcome = await gen.run(template, variables, school_id=req.school_id, task="grading.essay",
                            validate=make_validator(req.rubric))
    by_name = {c["criterion"]: c for c in outcome.data["criteria"]}
    criteria = [CriterionScore(criterion=r.criterion, score=_round_quarter(by_name[r.criterion]["score"]),
                               max_points=r.points, comment=by_name[r.criterion]["comment"]) for r in req.rubric]
    return EssayResponse(criteria=criteria, total=sum(c.score for c in criteria),
                         max_total=sum(r.points for r in req.rubric),
                         feedback_for_student=outcome.data["feedback_for_student"],
                         confidence=outcome.data["confidence"], template=outcome.template_ref, model=outcome.model)
