import { FormControl } from '@angular/forms';
import { noWhitespaceValidator } from './no-whitespace.validator';

describe('noWhitespaceValidator', () => {
  it('returns null for an empty string (delegated to Validators.required)', () => {
    const control = new FormControl('');
    expect(noWhitespaceValidator(control)).toBeNull();
  });

  it('returns whitespace error when value contains only spaces, tabs, or newlines', () => {
    expect(noWhitespaceValidator(new FormControl('   '))).toEqual({ whitespace: true });
    expect(noWhitespaceValidator(new FormControl('\t\n  '))).toEqual({ whitespace: true });
  });

  it('returns null when value contains non-whitespace characters', () => {
    expect(noWhitespaceValidator(new FormControl('Angular 實戰'))).toBeNull();
    expect(noWhitespaceValidator(new FormControl('  有效內容  '))).toBeNull();
  });
});
