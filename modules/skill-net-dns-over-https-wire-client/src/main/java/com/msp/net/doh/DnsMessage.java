package com.msp.net.doh;

import java.util.List;
import java.util.Objects;

/**
 * Decoded RFC 1035 DNS wire message.
 */
public record DnsMessage(
        int transactionId,
        boolean response,
        int opcode,
        boolean authoritative,
        boolean truncated,
        boolean recursionDesired,
        boolean recursionAvailable,
        int rcode,
        List<DnsQuestion> questions,
        List<DnsResourceRecord> answers,
        List<DnsResourceRecord> authorities,
        List<DnsResourceRecord> additionals
) {
    public DnsMessage {
        Objects.requireNonNull(questions, "questions must not be null");
        Objects.requireNonNull(answers, "answers must not be null");
        Objects.requireNonNull(authorities, "authorities must not be null");
        Objects.requireNonNull(additionals, "additionals must not be null");
        questions = List.copyOf(questions);
        answers = List.copyOf(answers);
        authorities = List.copyOf(authorities);
        additionals = List.copyOf(additionals);
    }

    public DnsResponseCode responseCode() {
        return DnsResponseCode.fromCode(rcode);
    }

    public boolean isSuccess() {
        return rcode == DnsResponseCode.NOERROR.code();
    }

    public List<String> answerData() {
        return answers.stream().map(DnsResourceRecord::data).toList();
    }
}
