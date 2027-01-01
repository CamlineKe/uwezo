import { HttpErrorResponse } from '@angular/common/http';

export interface FieldProblem {
  field: string;
  code: string;
  message: string;
}

export interface Problem {
  type: string;
  title: string;
  status: number;
  detail: string;
  errors: FieldProblem[];
}

export function readProblem(error: unknown): Problem | null {
  if (!(error instanceof HttpErrorResponse)) {
    return null;
  }
  const body: unknown = error.error;
  if (!isRecord(body)) {
    return {
      type: 'unknown',
      title: 'Request failed',
      status: error.status,
      detail: 'The request failed.',
      errors: [],
    };
  }
  return {
    type: readString(body['type'], 'unknown'),
    title: readString(body['title'], 'Request failed'),
    status: typeof body['status'] === 'number' ? body['status'] : error.status,
    detail: readString(body['detail'], 'The request failed.'),
    errors: readFieldErrors(body['errors']),
  };
}

export function fieldMessage(problem: Problem | null, field: string): string {
  if (!problem) {
    return '';
  }
  const match = problem.errors.find((item) => item.field === field);
  return match?.message ?? '';
}

function readFieldErrors(value: unknown): FieldProblem[] {
  if (!Array.isArray(value)) {
    return [];
  }
  return value.flatMap((item) => {
    if (!isRecord(item) || typeof item['field'] !== 'string') {
      return [];
    }
    return [
      {
        field: item['field'],
        code: readString(item['code'], 'invalid'),
        message: readString(item['message'], 'This field is invalid.'),
      },
    ];
  });
}

function readString(value: unknown, fallback: string): string {
  return typeof value === 'string' && value.length > 0 ? value : fallback;
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null;
}
