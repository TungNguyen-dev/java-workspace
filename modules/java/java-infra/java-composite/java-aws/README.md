# java-aws

AWS SDK v2 service wrappers and client factories. Root package: `tungnn.tutor.java.aws`.

| Package | Content |
| --- | --- |
| `client` | `AwsClientFactory` implementations (default and LocalStack), `AwsProfileRegistry`, profile and credentials helpers |
| `service.<name>` | Static `*Utils` classes per AWS service (ACM, API Gateway, Auto Scaling, CloudFormation, CloudFront, CloudWatch, Cognito, ...) |
| `demo` | `DemoDefaultProfile`, `DemoAssumeRole` |

## Configuration

`AWS_PROFILE`, `AWS_CONFIG_FILE`, `AWS_SHARED_CREDENTIALS_FILE`, `AWS_REGION` (see `dev.env`).
