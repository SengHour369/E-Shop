"""Bounded reference data, never instructions or verified live business results."""
from typing import Literal
from pydantic import BaseModel, ConfigDict, Field


class ReferenceExample(BaseModel):
    model_config = ConfigDict(extra='forbid')
    prompt: str = Field(min_length=1, max_length=1000)
    response: str = Field(min_length=1, max_length=1500)
    source: Literal['reviewed_training', 'synthetic_seed'] = 'reviewed_training'
