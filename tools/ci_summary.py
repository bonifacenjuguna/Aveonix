"""Writes test or lint results to the run's summary page. Usage: ci_summary.py tests|lint"""
import glob, os, sys, xml.etree.ElementTree as ET

def tests():
    total = failed = skipped = 0
    names = []
    for path in glob.glob("core/build/test-results/test/*.xml"):
        suite = ET.parse(path).getroot()
        total += int(suite.get("tests", 0))
        failed += int(suite.get("failures", 0)) + int(suite.get("errors", 0))
        skipped += int(suite.get("skipped", 0))
        names += [f"- {case.get('classname')}: {case.get('name')}" for case in suite.iter("testcase")
                  if case.find("failure") is not None or case.find("error") is not None]
    if not total:
        return ["## Tests: no results (the build stopped before the tests ran)"]
    return [f"## Tests: {total - failed - skipped} passed, {failed} failed, {skipped} skipped"] + names[:30]

def lint():
    reports = glob.glob("app/build/reports/lint-results*.xml")
    if not reports:
        return ["## Lint: no report (the build stopped before lint ran)"]
    issues = list(ET.parse(reports[0]).getroot().iter("issue"))
    errors = [i for i in issues if i.get("severity") in ("Error", "Fatal")]
    lines = [f"## Lint: {len(errors)} errors, {len(issues) - len(errors)} other notes"]
    for issue in errors[:30]:
        where = issue.find("location")
        at = f"{os.path.basename(where.get('file', ''))}:{where.get('line', '?')}" if where is not None else ""
        lines.append(f"- {issue.get('id')} {at}: {issue.get('message')}")
    return lines

report = "\n".join({"tests": tests, "lint": lint}[sys.argv[1]]())
print(report)
if os.environ.get("GITHUB_STEP_SUMMARY"):
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a") as summary:
        summary.write(report + "\n")
