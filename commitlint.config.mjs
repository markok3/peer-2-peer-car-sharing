// Conventional Commits (migration step 12 v7): the type decides the next version of the component the commit touches
// (feat: minor, fix and perf: patch, "!" or a BREAKING CHANGE footer: major; docs, chore, refactor, build, ci: none).
// Checked by the CI workflow on pull requests and pushes to main.
export default {
  extends: ['@commitlint/config-conventional'],
  // Local merges ("Merge: business metrics") carry no version change of their own
  ignores: [(message) => message.startsWith('Merge')],
  rules: {
    // Sentence case is fine ("feat(trips): Extra km charges"); long bodies and footers too
    'subject-case': [0],
    'body-max-line-length': [0],
    'footer-max-line-length': [0],
  },
};
