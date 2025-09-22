package com.crediya.aws.lambda;

import java.util.List;

public record SummaryMessage(
    List<Total> totalList,
    List<String> recipients
) {}
