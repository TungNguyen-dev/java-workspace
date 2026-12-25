# java-aws

AWS SDK v2 service wrappers and client factories. Root package: `tungnn.tutor.java.aws`.

| Package | Content |
| --- | --- |
| `client` | `AwsClientFactory` implementations (default and LocalStack), `AwsProfileRegistry`, profile and credentials helpers |
| `service.<name>` | Static `*Utils` classes per AWS service (ACM, API Gateway, Auto Scaling, CloudFormation, CloudFront, CloudWatch, Cognito, ...) |
| `demo` | `DemoDefaultProfile`, `DemoAssumeRole` |

## Configuration

All variables are optional.

| Variable | Default | Meaning |
| --- | --- | --- |
| `AWS_PROFILE` | AWS SDK default (`default`) | Profile |
| `AWS_CONFIG_FILE` | AWS SDK default (`~/.aws/config`) | Config file |
| `AWS_SHARED_CREDENTIALS_FILE` | AWS SDK default (`~/.aws/credentials`) | Credentials file |
| `AWS_REGION` | AWS SDK default (the region of the profile) | Region, also used by the Bedrock provider of `java-ai` |
| `AWS_SDK_ENABLE_METRICS` | `false` | `true` enables SDK metrics in `AwsDefaultClientFactory` |
