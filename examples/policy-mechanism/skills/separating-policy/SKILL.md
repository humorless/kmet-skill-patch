---
name: separating-policy
description: Use when a function shared by several callers is about to serve a new caller with its own values or rules, when shared code has a flag, special case or default that belongs to one caller, or when a review finds a business decision inside general code
---

# Separating Policy

**Policy** is a decision that a named person would change for a reason you can state: a limit, a price, quiet hours, who is exempt. **Mechanism** is the code that carries it out, whoever decides. Mechanism takes policy as an argument; each caller holds its own.

## Steps

1. List the decisions in the shared code, including those in flags, named constants and **default arguments**.
2. Name the owner of each. No owner who would change it: leave it where it is.
3. Make each a required argument of the mechanism, as data or a function.
4. Move each value to its owner: the calling module, or one policy map. Update every caller, also those that used the default.
5. Test the mechanism with values that no caller uses, and each caller's policy through that caller.

## Example

```typescript
// Before: `true` hides who decided, and 3 is billing's rule
nextStep(msg, { marketing: true });
function nextStep(msg, { marketing = false } = {}) {
  return msg.attempts >= (marketing ? 1 : 3) ? "drop" : "send";
}

// Still mixed: the flag is gone, but billing's 3 is now everyone's default
function nextStep(msg, { maxAttempts = 3 } = {}) { /* ... */ }

// After: every caller states its own rule
function nextStep(msg, { maxAttempts }) {
  return msg.attempts >= maxAttempts ? "drop" : "send";
}
nextStep(invoice, { maxAttempts: 3 });  // billing
nextStep(campaign, { maxAttempts: 1 }); // marketing
```

## How far to go

- Separate within the current files at once. Extract a new module or library only when a second use exists.
- Behaviour stays the same for existing callers.
- If the task is something else, such as a bug fix, do that task and mention the mixed policy in your report.
