# C++ runner module

The C++ code runner is integrated into the shared online runner:

- `backend/runners/cpp.js` compiles single-file C++17 programs with `g++`.
- `backend/tests/cpp.test.js` covers compilation, stdin, diagnostics, timeouts,
  output limits, and process failures.
- `frontend/templates/cpp.txt` provides the C++ starter program.

Run the application from the repository root with `node backend/server.js`,
then open `http://127.0.0.1:3000/` and choose **C++**. The host must have a
working `g++` executable on `PATH`.

Run the C++ runner tests with `node --test backend/tests/cpp.test.js`.
