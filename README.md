# Parallel Downloader

A multi-threaded file downloader written in Kotlin that leverages HTTP range requests to download files in parallel.

## Architecture
1. **Metadata Fetch** - Sends a HEAD request to retrieve:
   - File size (Content-Length header)
   - Range request support (Accept-Ranges header)
   - Validates that the server supports parallel downloads

2. **Range Splitting** - Calculates optimal byte ranges for parallel download:
   - Determines thread count based on CPU cores (max 8, min 1)
   - Distributes file size evenly across threads
   - Handles remainder bytes for perfect coverage

3. **Parallel Download** - Launches concurrent download workers:
   - Each worker downloads its assigned byte range
   - Uses RandomAccessFile for synchronized writes
   - Implements retry logic with exponential backoff
   - Reports progress independently per worker

4. **Error Handling**:
   - Validates server capabilities before download
   - Gracefully handles network failures with retries
   - Clear error messages for troubleshooting

## Requirements

- **Java 25 or higher** (configured in build.gradle.kts)
- **Kotlin 2.3.20** (via gradle plugin)
- Gradle 7.x or higher

## Building

### From Source

```bash
./gradlew build
```

Create a JAR file:

```bash
./gradlew jar
```

The compiled JAR will be available at: `build/libs/parallel_downloader-1.0.jar`

## Usage

### Via Command Line

Run the application with a URL as argument:

```bash
./gradlew run --args="<URL>"
```

Example:

```bash
./gradlew run --args="https://example.com/largefile.zip"
```

The file will be downloaded to the current working directory and the full path will be printed upon completion.


## Testing

Run all tests:

```bash
./gradlew test
```

### Test Coverage

The project includes comprehensive integration tests:

- **Downloads a file correctly** - Tests basic single-file download
- **Downloads multiple ranges correctly** - Tests parallel range splitting and reassembly
- **Retries and eventually succeeds** - Validates retry logic with transient failures
- **Fails after max retries are exceeded** - Ensures proper error handling after exhausting retries
- **Metadata validation** - Tests server capability verification
- **Range splitting logic** - Tests optimal range calculation
- **Filename extraction** - Tests URL parsing and filename extraction

Test results are available in: `build/test-results/test/`


## Future Improvements

- **In-Memory Mode** - Optional in-memory buffering for small files when heap space permits
- **Performance Benchmarking** - Auto-tuning between memory/stream modes based on measured throughput
- **Conservative Thread Scaling** - Adaptive thread count based on download speed and system load
- **Resume Support** - Ability to resume interrupted downloads
- **Progress Tracking** - Detailed progress callbacks and statistics
- **Connection Pooling** - Reuse connections across multiple downloads
- **Custom Headers** - Support for authentication and custom headers


