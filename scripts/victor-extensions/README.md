# VictorExtensions developer kit

Select **VictorExtensions** in VictorSuite’s features menu. This copies the bundled kit to ~/victor-extensions once. If that path exists, move it manually before retrying. The menu never overwrites an existing directory, installs packages or submits terminal commands. Python 3.10+ is required. In a checkout, work from scripts/victor-extensions instead.

## Try a local project

```sh
cd ~/victor-extensions
python vext.py new tools.vext --id demo.tools --name "Plugin summary"
python vext.py new night.vtheme --id demo.night --name "Night"
python vext.py new review.vflow --id demo.review --name "Suite review" --request plugins.summary --request toolbox.summary --require demo.tools@1.0.0
python vext.py check review.vflow tools.vext night.vtheme
python vext.py new revised.vflow --id demo.review --name "Suite review" --version 1.1.0 --request toolbox.summary --require demo.tools@1.0.0
python vext.py diff --old review.vflow tools.vext --new revised.vflow tools.vext
```

## Target another host

```sh
python vext.py new health.vext --host VictorRoot --id demo.health --name Health
python vext.py check --host VictorRoot health.vext
python vext.py new archive.vext --host VictorFiles --id demo.archive --name Archive
python vext.py check --host VictorFiles archive.vext
```

Use one host per batch. Supported requests are plugins.summary and toolbox.summary for VictorSuite, toolbox.summary and modules.summary for VictorRoot, and archive.summary and selection.summary for VictorFiles. Themes declare no access. Creation validates one manifest. Check every dependency together before sharing. Compare two complete batches to review added or removed capabilities, exact versions and byte changes. A digest cannot verify who published the file.

The [pinned reference reader](https://github.com/Victorious93/victorious-fleet/tree/200929f1ce9b6a08691ab892005e4f73fe5b3115/victor-extensions) handles validation. No flow runs and no command-line plugin is registered or enabled.
