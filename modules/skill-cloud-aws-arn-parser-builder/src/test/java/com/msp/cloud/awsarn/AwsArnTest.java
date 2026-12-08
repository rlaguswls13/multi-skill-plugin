package com.msp.cloud.awsarn;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class AwsArnTest {

    @Test
    void parseS3ArnWithEmptyRegionAndAccount() {
        AwsArn arn = AwsArn.parse("arn:aws:s3:::prod-artifacts-bucket/releases/v2/app.jar");
        assertEquals("aws", arn.partition());
        assertEquals("s3", arn.service());
        assertEquals("", arn.region());
        assertEquals("", arn.accountId());
        assertEquals("prod-artifacts-bucket/releases/v2/app.jar", arn.resource());
        assertEquals("prod-artifacts-bucket", arn.resourceType());
        assertEquals("/", arn.resourceDelimiter());
        assertEquals("releases/v2/app.jar", arn.resourceId());
        assertEquals("arn:aws:s3:::prod-artifacts-bucket/releases/v2/app.jar", arn.toArnString());
    }

    @Test
    void parseLambdaAndIamArnsWithColonAndSlashDelimiters() {
        AwsArn lambda = AwsArn.parse("arn:aws:lambda:ap-northeast-2:123456789012:function:order-processor:prod");
        assertEquals("lambda", lambda.service());
        assertEquals("ap-northeast-2", lambda.region());
        assertEquals("123456789012", lambda.accountId());
        assertEquals("function", lambda.resourceType());
        assertEquals(":", lambda.resourceDelimiter());
        assertEquals("order-processor:prod", lambda.resourceId());

        AwsArn iamManaged = AwsArn.parse("arn:aws:iam::aws:policy/ReadOnlyAccess");
        assertEquals("aws", iamManaged.accountId());
        assertEquals("policy", iamManaged.resourceType());
        assertEquals("/", iamManaged.resourceDelimiter());
        assertEquals("ReadOnlyAccess", iamManaged.resourceId());
    }

    @Test
    void fluentBuilderConstructsValidArns() {
        AwsArn dynamo = AwsArn.builder()
                .partition("aws-us-gov")
                .service("dynamodb")
                .region("us-gov-west-1")
                .accountId("987654321098")
                .resourceWithSlash("table", "Orders")
                .build();

        assertEquals("arn:aws-us-gov:dynamodb:us-gov-west-1:987654321098:table/Orders", dynamo.toArnString());

        AwsArn sns = dynamo.toBuilder()
                .service("sns")
                .resource("order-events")
                .build();
        assertEquals("", sns.resourceType());
        assertEquals("order-events", sns.resourceId());
    }

    @Test
    void wildcardMatcherSupportsStarAndQuestionMarkPerSegment() {
        AwsArn s3Object = AwsArn.parse("arn:aws:s3:::prod-data/tenant-01/report.csv");
        assertTrue(s3Object.matches("arn:aws:s3:::prod-data/tenant-??/*.csv"));
        assertTrue(s3Object.matches("arn:aws:s3:::*"));
        assertTrue(s3Object.matches("*"));
        assertFalse(s3Object.matches("arn:aws:s3:::prod-data/tenant-?/*.csv"));
        assertFalse(s3Object.matches("arn:aws:s3:::staging-data/*"));

        assertTrue(AwsArnMatcher.matches(
                "arn:aws:dynamodb:ap-northeast-*:123456789012:table/Orders-*",
                "arn:aws:dynamodb:ap-northeast-2:123456789012:table/Orders-2026"
        ));
        assertFalse(AwsArnMatcher.matches(
                "arn:aws:dynamodb:us-east-1:123456789012:table/*",
                "arn:aws:dynamodb:ap-northeast-2:123456789012:table/Orders-2026"
        ));
    }

    @Test
    void strictValidationRejectsMalformedArns() {
        assertFalse(AwsArn.isValid(null));
        assertFalse(AwsArn.isValid(""));
        assertFalse(AwsArn.isValid("not-an-arn"));
        assertFalse(AwsArn.isValid("arn:aws:s3::")); // fewer than 6 parts
        assertFalse(AwsArn.isValid("arn:AWS:s3:::bucket")); // uppercase partition
        assertFalse(AwsArn.isValid("arn:aws:iam::12345:role/Admin")); // invalid 5-digit account
        assertFalse(AwsArn.isValid("arn:aws:s3:::")); // empty resource

        assertThrows(IllegalArgumentException.class, () -> AwsArn.parse("arn:aws:iam::bad-acct:role/Admin"));
    }
}
