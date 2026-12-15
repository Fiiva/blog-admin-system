import { AbstractControl, ValidationErrors, ValidatorFn } from '@angular/forms';

/**
 * 拒絕只包含空白字元的字串；空字串交由 Validators.required 處理，避免重複錯誤。
 */
export const noWhitespaceValidator: ValidatorFn = (
  control: AbstractControl
): ValidationErrors | null => {
  const value = control.value;
  if (typeof value !== 'string' || value.length === 0) {
    return null;
  }
  return value.trim().length === 0 ? { whitespace: true } : null;
};
