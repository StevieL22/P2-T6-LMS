/** Error thrown by every M4 call, carrying the backend's error code when there is one. */
export class M4ApiError extends Error {
  status: number;
  code?: string;
  fieldErrors: { field: string; message: string }[];

  constructor(status: number, message: string, code?: string, fieldErrors: { field: string; message: string }[] = []) {
    super(message);
    this.name = "M4ApiError";
    this.status = status;
    this.code = code;
    this.fieldErrors = fieldErrors;
  }
}
