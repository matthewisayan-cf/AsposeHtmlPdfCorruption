# Aspose PDF Corruption Reproducer

A minimal, self-contained Java application to reproduce PDF corruption issues with repeated HTML to PDF conversions using Aspose.HTML.

## Purpose

This tool is designed to help diagnose and demonstrate potential corruption issues when converting HTML to PDF repeatedly. It:

1. Takes an HTML file as input
2. Converts it to PDF multiple times (configurable)
3. Validates each generated PDF for corruption indicators
4. Generates detailed reports for analysis

## Requirements

- **Java**: JDK 17+
- **Gradle**: 8.0+ for building
- **Aspose License**: Optional - place `Aspose.Total.lic` in project root

## Project Structure

```
AsposeHtmlPdfCorruption/
├── build.gradle                     # Gradle build configuration
├── settings.gradle                  # Gradle settings
├── Aspose.Total.lic                 # License file (git-ignored)
├── sample.html                      # Sample HTML file
└── src/
    └── main/
        ├── java/
        │   └── com/
        │       └── example/
        │           ├── HtmlToPdfConverter.java
        │           └── CorruptionReproducer.java
        └── resources/
            └── logback.xml
```

## Setup

### 1. Ensure Java 17+ is Installed

```bash
java -version
# Should show Java 17 or higher
```

### 2. Configure Aspose License (Optional but Recommended)

Place your `Aspose.Total.lic` license file in the project root directory:

```
AsposeHtmlPdfCorruption/
├── Aspose.Total.lic     ← Place here
├── build.gradle
└── ...
```

The application will automatically detect and load the license. Without a license, trial watermarks will be added to PDFs.

**Note**: License files are git-ignored and won't be committed.

### 3. Build the Project

```bash
gradle clean shadowJar
```

This creates an executable JAR with all dependencies:
```
build/libs/aspose-pdf-corruption-reproducer-1.0.0.jar
```

## Usage

### Basic Usage

Run with defaults (uses `sample.html`, 10 iterations):
```bash
java -jar build/libs/aspose-pdf-corruption-reproducer-1.0.0.jar
```

Specify HTML file:
```bash
java -jar build/libs/aspose-pdf-corruption-reproducer-1.0.0.jar myform.html
```

Specify HTML file and number of iterations:
```bash
java -jar build/libs/aspose-pdf-corruption-reproducer-1.0.0.jar myform.html 100
```

### Command Line Arguments

| Argument | Description | Default |
|----------|-------------|---------|
| `[input-html-file]` | Path to HTML file to convert | `sample.html` |
| `[iterations]` | Number of HTML to PDF conversions to perform | `10` |

Output is always written to `output_<timestamp>` directory in the current working directory.

## Output

The tool generates:

1. **PDF Files**: `iteration_001.pdf`, `iteration_002.pdf`, etc.
2. **CSV Report**: `corruption_report_<timestamp>.csv` with detailed metrics for each iteration

### CSV Report Columns

- **Iteration**: Iteration number
- **Timestamp**: When the conversion was performed
- **Success**: Whether conversion succeeded (YES/NO)
- **PDF Size (bytes)**: Size of generated PDF
- **Page Count**: Number of pages in PDF
- **Text Length (chars)**: Amount of text extracted from PDF
- **Corrupted**: Whether corruption was detected (YES/NO)
- **Corruption Reason**: Details about detected corruption
- **Duration (ms)**: Time taken for conversion
- **Error Message**: Error details if conversion failed

## Corruption Detection

The tool uses smart baseline comparison to detect corruption:

1. **Baseline Establishment**: First successful PDF establishes expected metrics (size, text length, page count)
2. **Size Deviation**: Flags PDFs that are >50% smaller than baseline
3. **Text Content Deviation**: Flags PDFs with >70% less text than baseline
4. **Page Count Consistency**: Flags PDFs with different page counts
5. **Structural Integrity**: Verifies PDF can be opened and parsed
6. **Complete Failures**: Flags PDFs with no extractable text

This approach handles trial watermarks and focuses on detecting significant deviations that indicate corruption.

## Example Output

```
================================================================================
Aspose PDF Corruption Reproducer
================================================================================
Input HTML file: /path/to/sample.html
Output directory: /path/to/output_20250120_143022
Running 10 iterations
================================================================================
Reading HTML file...
HTML file read successfully. Size: 5432 bytes
================================================================================

ITERATION 1/10
--------------------------------------------------------------------------------
Converting HTML to PDF...
PDF generated. Size: 15234 bytes
PDF saved: iteration_001.pdf
Iteration 1 completed in 1245 ms
✓ PDF appears valid
--------------------------------------------------------------------------------

ITERATION 2/10
--------------------------------------------------------------------------------
Converting HTML to PDF...
PDF generated. Size: 932 bytes
PDF saved: iteration_002.pdf
Iteration 2 completed in 1187 ms
⚠ CORRUPTION DETECTED: Very small file size (932 bytes); No text content extracted
--------------------------------------------------------------------------------
...

================================================================================
SUMMARY
================================================================================
Total iterations: 10
Successful conversions: 10
Failed conversions: 0
Corrupted PDFs detected: 3
Total time: 12450 ms
Average time per iteration: 1245 ms
================================================================================
CSV report generated: corruption_report_20250120_143022.csv
```

## Quick Start

```bash
# Build
gradle clean shadowJar

# Run with defaults (sample.html, 10 iterations)
java -jar build/libs/aspose-pdf-corruption-reproducer-1.0.0.jar

# Run with custom HTML and iteration count
java -jar build/libs/aspose-pdf-corruption-reproducer-1.0.0.jar myform.html 100
```

## Sending to Aspose Support

When submitting this reproducer to Aspose support:

1. **Package the entire project**:
   ```bash
   zip -r aspose-corruption-reproducer.zip aspose-pdf-corruption-reproducer/
   ```

2. **Include**:
   - All source files (already in the project)
   - Your specific HTML file that demonstrates the issue
   - Generated CSV report showing corruption
   - Sample corrupted PDF files
   - Build instructions (this README)

3. **Provide**:
   - Java version: `java -version`
   - Gradle version: `gradle -version`
   - Aspose.HTML version (in `build.gradle`)
   - Description of observed corruption

## Troubleshooting

### Build Failures

```bash
# Clean Gradle cache
gradle clean

# Rebuild with dependency refresh
gradle clean shadowJar --refresh-dependencies
```

### Out of Memory

For large HTML files or many iterations:
```bash
java -Xmx4g -jar build/libs/aspose-pdf-corruption-reproducer-1.0.0.jar input.html
```

## How It Works

1. **Baseline Establishment**: First successful PDF sets expected metrics (size, text length, page count)
2. **Comparison**: Each subsequent PDF is compared against the baseline
3. **Detection**: Flags PDFs with:
   - >50% size deviation
   - >70% text content reduction
   - Page count mismatches
   - Complete rendering failures

This approach handles trial watermarks gracefully while detecting real corruption.

