package com.campusbadminton.booking.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.config.AiProperties;
import com.campusbadminton.booking.mapper.BookingOrderMapper;
import com.campusbadminton.booking.mapper.CourtMapper;
import com.campusbadminton.booking.mapper.UserMapper;
import com.campusbadminton.booking.model.dto.response.AlternativeSlotResponse;
import com.campusbadminton.booking.model.dto.response.BookingSummaryResponse;
import com.campusbadminton.booking.model.dto.response.RecommendationItemResponse;
import com.campusbadminton.booking.model.dto.response.ReviewAssistItemResponse;
import com.campusbadminton.booking.model.dto.response.RiskBookingItemResponse;
import com.campusbadminton.booking.model.entity.BookingOrder;
import com.campusbadminton.booking.model.entity.Court;
import com.campusbadminton.booking.model.entity.SysUser;
import com.campusbadminton.booking.model.enums.BookingStatus;
import com.campusbadminton.booking.model.enums.CheckInStatus;
import com.campusbadminton.booking.model.enums.UserRole;
import com.campusbadminton.booking.security.AuthUser;
import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

@Service
public class BookingAiService {

    private static final LocalTime SLOT_START = LocalTime.of(8, 0);
    private static final LocalTime SLOT_END = LocalTime.of(22, 0);
    private static final Duration SLOT_DURATION = Duration.ofHours(1);
    private static final Duration SLOT_STEP = Duration.ofMinutes(30);
    private static final DateTimeFormatter TIME_KEY_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final BookingOrderMapper bookingOrderMapper;
    private final CourtMapper courtMapper;
    private final UserMapper userMapper;
    private final AiProperties aiProperties;
    private final RestClient restClient;

    public BookingAiService(
            BookingOrderMapper bookingOrderMapper,
            CourtMapper courtMapper,
            UserMapper userMapper,
            AiProperties aiProperties,
            RestClient.Builder restClientBuilder
    ) {
        this.bookingOrderMapper = bookingOrderMapper;
        this.courtMapper = courtMapper;
        this.userMapper = userMapper;
        this.aiProperties = aiProperties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout((int) aiProperties.connectTimeout().toMillis());
        requestFactory.setReadTimeout((int) aiProperties.readTimeout().toMillis());
        this.restClient = restClientBuilder.baseUrl(aiProperties.baseUrl()).requestFactory(requestFactory).build();
    }

    public List<RecommendationItemResponse> getStudentRecommendations(AuthUser authUser, LocalDate bookingDate) {
        LocalDate targetDate = bookingDate == null ? LocalDate.now() : bookingDate;
        List<Court> courts = courtMapper.selectList(new LambdaQueryWrapper<Court>()
                .eq(Court::getOpenStatus, 1)
                .orderByAsc(Court::getCourtNo));
        if (courts.isEmpty()) {
            return List.of();
        }

        List<BookingOrder> approvedOnDate = bookingOrderMapper.selectApprovedByDate(targetDate);
        List<BookingOrder> recentAllBookings = bookingOrderMapper.selectByDateRange(targetDate.minusDays(14), targetDate.minusDays(1), null);
        List<BookingOrder> userHistory = bookingOrderMapper.selectByUserId(authUser.id());
        FeatureContext context = buildFeatureContext(recentAllBookings);
        UserBehaviorProfile profile = buildUserBehaviorProfile(userHistory, targetDate);

        List<RecommendationCandidate> candidates = new ArrayList<>();
        for (Court court : courts) {
            for (LocalTime start = SLOT_START; !start.plus(SLOT_DURATION).isAfter(SLOT_END); start = start.plus(SLOT_STEP)) {
                LocalTime end = start.plus(SLOT_DURATION);
                candidates.add(buildRecommendationCandidate(court, targetDate, start, end, approvedOnDate, context, profile));
            }
        }

        AiRecommendationResponse remote = callRecommendations(targetDate, candidates);
        List<RecommendationItemResponse> remoteResponses = mapRemoteRecommendations(candidates, remote);
        if (!remoteResponses.isEmpty()) {
            return remoteResponses;
        }
        return fallbackRecommendations(candidates);
    }

    public PageResponse<ReviewAssistItemResponse> pageReviewAssist(long current, long size, LocalDate bookingDate) {
        Page<BookingSummaryResponse> page = new Page<>(current, size);
        List<BookingSummaryResponse> pendingBookings = bookingOrderMapper.selectAdminBookings(
                page,
                BookingStatus.PENDING.name(),
                bookingDate,
                null,
                null
        );
        if (pendingBookings.isEmpty()) {
            return new PageResponse<>(page.getCurrent(), page.getSize(), page.getTotal(), List.of());
        }

        LocalDate start = pendingBookings.stream()
                .map(BookingSummaryResponse::bookingDate)
                .min(LocalDate::compareTo)
                .orElse(LocalDate.now())
                .minusDays(14);
        LocalDate end = pendingBookings.stream()
                .map(BookingSummaryResponse::bookingDate)
                .max(LocalDate::compareTo)
                .orElse(LocalDate.now());
        List<BookingOrder> recentBookings = bookingOrderMapper.selectByDateRange(start, end, null);
        Map<Long, List<BookingOrder>> userHistoryMap = recentBookings.stream()
                .collect(Collectors.groupingBy(BookingOrder::getUserId));
        Map<LocalDate, List<BookingOrder>> approvedByDate = recentBookings.stream()
                .filter(item -> BookingStatus.APPROVED.name().equals(item.getStatus()))
                .collect(Collectors.groupingBy(BookingOrder::getBookingDate));

        List<ReviewAssistCandidate> candidates = pendingBookings.stream()
                .map(item -> buildReviewAssistCandidate(
                        item,
                        userHistoryMap.getOrDefault(item.userId(), List.of()),
                        approvedByDate.getOrDefault(item.bookingDate(), List.of())
                ))
                .toList();

        List<ReviewAssistScore> scores = resolveReviewAssistScores(candidates);
        Map<Long, ReviewAssistCandidate> candidateMap = candidates.stream()
                .collect(Collectors.toMap(ReviewAssistCandidate::bookingId, item -> item));
        Map<String, ReviewAssistScore> winnerMap = scores.stream()
                .collect(Collectors.groupingBy(item -> candidateMap.get(item.bookingId()).conflictGroupKey()))
                .entrySet()
                .stream()
                .collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().stream()
                        .max(Comparator.comparingDouble(ReviewAssistScore::priorityScore))
                        .orElseThrow()));

        List<ReviewAssistItemResponse> records = scores.stream()
                .sorted(Comparator.comparingDouble(ReviewAssistScore::priorityScore).reversed())
                .map(score -> {
                    ReviewAssistCandidate candidate = candidateMap.get(score.bookingId());
                    boolean defaultSelected = !candidate.hasApprovedConflict()
                            && Objects.equals(winnerMap.get(candidate.conflictGroupKey()).bookingId(), candidate.bookingId());
                    String suggestedDecision = candidate.hasApprovedConflict()
                            ? "建议改期"
                            : defaultSelected ? "优先保留" : "建议调整";
                    return new ReviewAssistItemResponse(
                            candidate.bookingId(),
                            candidate.bookingNo(),
                            candidate.userName(),
                            candidate.courtName(),
                            suggestedDecision,
                            round(score.priorityScore()),
                            defaultSelected,
                            score.reasons(),
                            candidate.alternativeSlots().stream().limit(3).toList()
                    );
                })
                .toList();
        return new PageResponse<>(page.getCurrent(), page.getSize(), page.getTotal(), records);
    }

    public PageResponse<RiskBookingItemResponse> pageRiskBookings(long current, long size) {
        LocalDate today = LocalDate.now();
        List<BookingOrder> recentBookings = bookingOrderMapper.selectByDateRange(today.minusDays(60), today.plusDays(7), null);
        if (recentBookings.isEmpty()) {
            return PageResponse.fromList(current, size, List.of());
        }

        Map<Long, RiskEvaluation> evaluations = evaluateRiskBookings(recentBookings);
        Map<Long, SysUser> userMap = loadUsers(recentBookings.stream().map(BookingOrder::getUserId).collect(Collectors.toSet()));
        Map<Long, Court> courtMap = loadCourts(recentBookings.stream().map(BookingOrder::getCourtId).collect(Collectors.toSet()));

        List<RiskBookingItemResponse> records = recentBookings.stream()
                .map(booking -> toRiskResponse(booking, evaluations.get(booking.getId()), userMap, courtMap))
                .filter(Objects::nonNull)
                .sorted(Comparator.comparingDouble(RiskBookingItemResponse::riskScore).reversed())
                .toList();
        return PageResponse.fromList(current, size, records);
    }

    public Map<Long, RiskEvaluation> evaluateRiskBookings(List<BookingOrder> targetBookings) {
        if (targetBookings == null || targetBookings.isEmpty()) {
            return Map.of();
        }

        LocalDate minBookingDate = targetBookings.stream()
                .map(BookingOrder::getBookingDate)
                .filter(Objects::nonNull)
                .min(LocalDate::compareTo)
                .orElse(LocalDate.now());
        LocalDate maxBookingDate = targetBookings.stream()
                .map(BookingOrder::getBookingDate)
                .filter(Objects::nonNull)
                .max(LocalDate::compareTo)
                .orElse(LocalDate.now());

        List<BookingOrder> contextBookings = bookingOrderMapper.selectByDateRange(minBookingDate.minusDays(60), maxBookingDate.plusDays(7), null);
        Map<Long, List<BookingOrder>> userHistoryMap = contextBookings.stream()
                .collect(Collectors.groupingBy(BookingOrder::getUserId));
        Map<Long, SysUser> userMap = loadUsers(targetBookings.stream().map(BookingOrder::getUserId).collect(Collectors.toSet()));
        Map<Long, Court> courtMap = loadCourts(targetBookings.stream().map(BookingOrder::getCourtId).collect(Collectors.toSet()));

        List<RiskCandidate> candidates = targetBookings.stream()
                .map(item -> buildRiskCandidate(item, userHistoryMap.getOrDefault(item.getUserId(), List.of()), userMap, courtMap))
                .toList();

        AiRiskResponse remote = callAnomalyRisk(candidates);
        if (remote != null && remote.items() != null && !remote.items().isEmpty()) {
            return remote.items().stream().collect(Collectors.toMap(
                    RiskScore::bookingId,
                    item -> new RiskEvaluation(item.bookingId(), round(item.riskScore()), item.tags(), item.suggestion())
            ));
        }
        return fallbackRiskEvaluations(targetBookings, candidates);
    }

    private ReviewAssistCandidate buildReviewAssistCandidate(
            BookingSummaryResponse booking,
            List<BookingOrder> userHistory,
            List<BookingOrder> approvedBookingsOnDate
    ) {
        UserBehaviorProfile profile = buildUserBehaviorProfile(userHistory, booking.bookingDate());
        boolean hasApprovedConflict = approvedBookingsOnDate.stream()
                .anyMatch(item -> item.getCourtId().equals(booking.courtId())
                        && overlaps(item.getStartTime(), item.getEndTime(), booking.startTime(), booking.endTime()));
        double submitLeadScore = userHistory.stream()
                .anyMatch(item -> item.getCreatedAt() != null && item.getCreatedAt().isAfter(LocalDateTime.now().minusDays(7)))
                ? 0.7d
                : 1.0d;
        double fairnessScore = 1.0d - Math.min(1.0d, profile.recentApprovedCount() / 6.0d);
        double conflictDensity = Math.min(1.0d, approvedBookingsOnDate.stream()
                .filter(item -> overlaps(item.getStartTime(), item.getEndTime(), booking.startTime(), booking.endTime()))
                .count() / 4.0d);

        return new ReviewAssistCandidate(
                booking.id(),
                booking.bookingNo(),
                booking.userId(),
                booking.userName(),
                booking.courtId(),
                booking.courtName(),
                booking.bookingDate(),
                booking.startTime(),
                booking.endTime(),
                submitLeadScore,
                profile.noShowRate(),
                profile.cancelRate(),
                fairnessScore,
                conflictDensity,
                hasApprovedConflict,
                recommendAlternativeSlots(booking.userId(), booking.bookingDate(), booking.courtId(), booking.startTime(), booking.endTime())
        );
    }

    private RiskCandidate buildRiskCandidate(
            BookingOrder booking,
            List<BookingOrder> userHistory,
            Map<Long, SysUser> userMap,
            Map<Long, Court> courtMap
    ) {
        UserBehaviorProfile profile = buildUserBehaviorProfile(userHistory, LocalDate.now());
        long intenseApplyCount = userHistory.stream()
                .filter(item -> item.getCreatedAt() != null && booking.getCreatedAt() != null)
                .filter(item -> Math.abs(ChronoUnit.HOURS.between(item.getCreatedAt(), booking.getCreatedAt())) <= 6)
                .count();
        boolean lateCancel = BookingStatus.CANCELLED.name().equals(booking.getStatus())
                && booking.getUpdatedAt() != null
                && Duration.between(booking.getUpdatedAt(), LocalDateTime.of(booking.getBookingDate(), booking.getStartTime())).toHours() <= 24;
        long sameDayRushCount = userHistory.stream().filter(item -> item.getBookingDate().equals(booking.getBookingDate())).count();

        SysUser user = userMap.get(booking.getUserId());
        Court court = courtMap.get(booking.getCourtId());
        return new RiskCandidate(
                booking.getId(),
                booking.getBookingNo(),
                booking.getUserId(),
                user == null ? "未知用户" : user.getRealName(),
                court == null ? "未知场地" : court.getCourtName(),
                booking.getBookingDate(),
                booking.getStartTime(),
                booking.getEndTime(),
                booking.getStatus(),
                booking.getCheckInStatus(),
                intenseApplyCount,
                lateCancel,
                sameDayRushCount,
                profile.cancelRate(),
                profile.noShowRate()
        );
    }

    private RecommendationCandidate buildRecommendationCandidate(
            Court court,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            List<BookingOrder> approvedOnDate,
            FeatureContext context,
            UserBehaviorProfile profile
    ) {
        String timeBucket = timeBucket(startTime);
        long courtBookingCount = context.courtUsageCount().getOrDefault(court.getId(), 0L);
        long bucketCount = context.timeBucketUsageCount().getOrDefault(timeBucket, 0L);
        boolean hardConflict = approvedOnDate.stream()
                .anyMatch(item -> item.getCourtId().equals(court.getId()) && overlaps(item.getStartTime(), item.getEndTime(), startTime, endTime));

        return new RecommendationCandidate(
                court.getId(),
                court.getCourtNo(),
                court.getCourtName(),
                bookingDate,
                startTime,
                endTime,
                bookingDate.getDayOfWeek().name(),
                timeBucket,
                normalized(courtBookingCount, context.maxCourtUsage()),
                normalized(courtBookingCount, context.maxPossibleCourtUsage()),
                Math.max(profile.sameWeekdayRatio(bookingDate.getDayOfWeek()), profile.timePreference(timeBucket)),
                profile.cancelRate(),
                profile.approvalRate(),
                profile.recentFrequency(),
                hardConflict ? 1.0d : normalized(bucketCount, context.maxTimeBucketUsage()),
                hardConflict
        );
    }

    private FeatureContext buildFeatureContext(List<BookingOrder> recentAllBookings) {
        Map<Long, Long> courtUsage = recentAllBookings.stream()
                .filter(item -> BookingStatus.APPROVED.name().equals(item.getStatus()))
                .collect(Collectors.groupingBy(BookingOrder::getCourtId, Collectors.counting()));
        Map<String, Long> timeBucketUsage = recentAllBookings.stream()
                .filter(item -> BookingStatus.APPROVED.name().equals(item.getStatus()))
                .collect(Collectors.groupingBy(item -> timeBucket(item.getStartTime()), Collectors.counting()));
        long maxCourtUsage = courtUsage.values().stream().mapToLong(Long::longValue).max().orElse(1L);
        long maxTimeBucketUsage = timeBucketUsage.values().stream().mapToLong(Long::longValue).max().orElse(1L);
        return new FeatureContext(courtUsage, timeBucketUsage, maxCourtUsage, maxTimeBucketUsage, 14L * 27L);
    }

    private UserBehaviorProfile buildUserBehaviorProfile(List<BookingOrder> userHistory, LocalDate targetDate) {
        if (userHistory.isEmpty()) {
            return UserBehaviorProfile.empty();
        }
        long total = userHistory.size();
        long cancelled = userHistory.stream().filter(item -> BookingStatus.CANCELLED.name().equals(item.getStatus())).count();
        long approved = userHistory.stream().filter(item -> BookingStatus.APPROVED.name().equals(item.getStatus())).count();
        long noShow = userHistory.stream().filter(item -> CheckInStatus.NO_SHOW.name().equals(item.getCheckInStatus())).count();
        long recentCount = userHistory.stream().filter(item -> !item.getBookingDate().isBefore(targetDate.minusDays(7))).count();
        long recentApprovedCount = userHistory.stream()
                .filter(item -> BookingStatus.APPROVED.name().equals(item.getStatus()))
                .filter(item -> !item.getBookingDate().isBefore(targetDate.minusDays(14)))
                .count();
        Map<DayOfWeek, Long> weekdayCounts = userHistory.stream()
                .collect(Collectors.groupingBy(item -> item.getBookingDate().getDayOfWeek(), Collectors.counting()));
        Map<String, Long> timeBucketCounts = userHistory.stream()
                .collect(Collectors.groupingBy(item -> timeBucket(item.getStartTime()), Collectors.counting()));
        return new UserBehaviorProfile(total, cancelled, approved, noShow, recentCount, recentApprovedCount, weekdayCounts, timeBucketCounts);
    }

    private AiRecommendationResponse callRecommendations(LocalDate bookingDate, List<RecommendationCandidate> candidates) {
        if (!aiProperties.enabled()) {
            return null;
        }
        try {
            return restClient.post()
                    .uri("/predict/recommendations")
                    .body(new AiRecommendationRequest(aiProperties.deviceTarget(), bookingDate, candidates))
                    .retrieve()
                    .body(AiRecommendationResponse.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    private List<RecommendationItemResponse> mapRemoteRecommendations(
            List<RecommendationCandidate> candidates,
            AiRecommendationResponse remote
    ) {
        if (remote == null || remote.recommendations() == null || remote.recommendations().isEmpty()) {
            return List.of();
        }
        Map<String, RecommendationCandidate> candidateMap = candidates.stream()
                .collect(Collectors.toMap(RecommendationCandidate::slotKey, item -> item, (left, right) -> left));

        return remote.recommendations().stream()
                .map(item -> toRecommendationResponse(candidateMap.get(item.slotKey()), item))
                .filter(Objects::nonNull)
                .filter(item -> item.conflictRisk() < 0.95d)
                .limit(6)
                .toList();
    }

    private List<RecommendationItemResponse> fallbackRecommendations(List<RecommendationCandidate> candidates) {
        List<RecommendationCandidate> sorted = candidates.stream()
                .filter(item -> !item.hardConflict())
                .sorted(Comparator.comparingDouble(RecommendationCandidate::userHabitScore).reversed()
                        .thenComparingDouble(RecommendationCandidate::conflictDensity)
                        .thenComparingDouble(RecommendationCandidate::hotness)
                        .thenComparing(RecommendationCandidate::courtNo)
                        .thenComparing(RecommendationCandidate::startTime))
                .limit(6)
                .toList();

        List<RecommendationItemResponse> responses = new ArrayList<>();
        for (int i = 0; i < sorted.size(); i++) {
            RecommendationCandidate candidate = sorted.get(i);
            responses.add(new RecommendationItemResponse(
                    candidate.courtId(),
                    candidate.courtNo(),
                    candidate.courtName(),
                    candidate.bookingDate(),
                    candidate.startTime(),
                    candidate.endTime(),
                    round(Math.max(58d, 72d - i * 2d)),
                    round(clamp(0.68d + candidate.userHabitScore() * 0.12d - candidate.conflictDensity() * 0.08d, 0.52d, 0.86d)),
                    round(clamp(candidate.conflictDensity(), 0.04d, 0.88d)),
                    List.of("AI 服务暂不可用，已按历史偏好、场地热度和冲突情况返回基础推荐")
            ));
        }
        return responses;
    }

    private RecommendationItemResponse toRecommendationResponse(RecommendationCandidate candidate, RecommendationScore score) {
        if (candidate == null || score == null) {
            return null;
        }
        return new RecommendationItemResponse(
                candidate.courtId(),
                candidate.courtNo(),
                candidate.courtName(),
                candidate.bookingDate(),
                candidate.startTime(),
                candidate.endTime(),
                round(score.score()),
                round(score.successProbability()),
                round(score.conflictRisk()),
                score.reasons()
        );
    }

    private List<ReviewAssistScore> resolveReviewAssistScores(List<ReviewAssistCandidate> candidates) {
        AiReviewAssistResponse remote = callReviewAssist(candidates);
        if (remote != null && remote.items() != null && !remote.items().isEmpty()) {
            return remote.items();
        }
        return fallbackReviewAssist(candidates);
    }

    private AiReviewAssistResponse callReviewAssist(List<ReviewAssistCandidate> candidates) {
        if (!aiProperties.enabled()) {
            return null;
        }
        try {
            return restClient.post()
                    .uri("/predict/review-assist")
                    .body(new AiReviewAssistRequest(aiProperties.deviceTarget(), candidates))
                    .retrieve()
                    .body(AiReviewAssistResponse.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    private List<ReviewAssistScore> fallbackReviewAssist(List<ReviewAssistCandidate> candidates) {
        return candidates.stream()
                .map(item -> {
                    double priorityScore = item.hasApprovedConflict() ? 46d : 72d;
                    if (item.submitLeadScore() >= 0.9d) {
                        priorityScore += 6d;
                    }
                    if (item.noShowRate() <= 0.1d) {
                        priorityScore += 8d;
                    }
                    if (item.cancelRate() <= 0.2d) {
                        priorityScore += 5d;
                    }
                    if (item.conflictDensity() >= 0.6d) {
                        priorityScore -= 6d;
                    }

                    List<String> reasons = new ArrayList<>();
                    reasons.add("AI 服务暂不可用，已按冲突情况和基础履约表现给出降级建议");
                    if (item.hasApprovedConflict()) {
                        reasons.add("该预约与已通过记录冲突，建议优先改期");
                    } else if (item.submitLeadScore() >= 0.9d) {
                        reasons.add("该申请提交更早，可优先保留");
                    }
                    if (item.noShowRate() <= 0.1d) {
                        reasons.add("申请人历史履约较稳定");
                    }
                    return new ReviewAssistScore(item.bookingId(), clamp(priorityScore, 10d, 95d), reasons);
                })
                .toList();
    }

    private AiRiskResponse callAnomalyRisk(List<RiskCandidate> candidates) {
        if (!aiProperties.enabled()) {
            return null;
        }
        try {
            return restClient.post()
                    .uri("/predict/anomaly-risk")
                    .body(new AiRiskRequest(aiProperties.deviceTarget(), candidates))
                    .retrieve()
                    .body(AiRiskResponse.class);
        } catch (Exception ignored) {
            return null;
        }
    }

    private Map<Long, RiskEvaluation> fallbackRiskEvaluations(List<BookingOrder> targetBookings, List<RiskCandidate> candidates) {
        Map<Long, BookingOrder> bookingMap = targetBookings.stream()
                .collect(Collectors.toMap(BookingOrder::getId, item -> item));
        Map<Long, RiskEvaluation> result = new HashMap<>();

        for (RiskCandidate candidate : candidates) {
            BookingOrder booking = bookingMap.get(candidate.bookingId());
            double riskScore = resolveStoredRiskScore(booking, candidate);
            List<String> tags = resolveStoredRiskTags(booking, candidate);
            result.put(candidate.bookingId(), new RiskEvaluation(
                    candidate.bookingId(),
                    round(riskScore),
                    tags,
                    riskSuggestion(riskScore)
            ));
        }
        return result;
    }

    private double resolveStoredRiskScore(BookingOrder booking, RiskCandidate candidate) {
        if (booking != null && booking.getAiRiskScore() != null) {
            return booking.getAiRiskScore().doubleValue();
        }
        if (CheckInStatus.NO_SHOW.name().equals(candidate.checkInStatus())) {
            return 72d;
        }
        if (candidate.lateCancel()) {
            return 58d;
        }
        if (BookingStatus.CANCELLED.name().equals(candidate.status())) {
            return 36d;
        }
        return 24d;
    }

    private List<String> resolveStoredRiskTags(BookingOrder booking, RiskCandidate candidate) {
        if (booking != null && booking.getAiRiskTags() != null && !booking.getAiRiskTags().isBlank()) {
            return List.of(booking.getAiRiskTags().split(",")).stream()
                    .map(String::trim)
                    .filter(item -> !item.isBlank())
                    .toList();
        }
        if (CheckInStatus.NO_SHOW.name().equals(candidate.checkInStatus())) {
            return List.of("存在爽约风险");
        }
        if (candidate.lateCancel()) {
            return List.of("临近开场取消");
        }
        return List.of("待AI复核");
    }

    private String riskSuggestion(double riskScore) {
        if (riskScore >= 70d) {
            return "建议管理员重点核查并限制重复占坑行为";
        }
        if (riskScore >= 45d) {
            return "建议审核时结合历史履约情况人工复核";
        }
        return "当前风险可控，按常规流程处理";
    }

    private RiskBookingItemResponse toRiskResponse(
            BookingOrder booking,
            RiskEvaluation evaluation,
            Map<Long, SysUser> userMap,
            Map<Long, Court> courtMap
    ) {
        if (booking == null) {
            return null;
        }
        RiskEvaluation actualEvaluation = evaluation == null
                ? new RiskEvaluation(booking.getId(), 24d, List.of("待AI复核"), "当前风险可控，按常规流程处理")
                : evaluation;
        SysUser user = userMap.get(booking.getUserId());
        Court court = courtMap.get(booking.getCourtId());
        return new RiskBookingItemResponse(
                booking.getId(),
                booking.getBookingNo(),
                booking.getUserId(),
                user == null ? "未知用户" : user.getRealName(),
                court == null ? "未知场地" : court.getCourtName(),
                booking.getBookingDate(),
                booking.getStartTime(),
                booking.getEndTime(),
                booking.getStatus(),
                booking.getCheckInStatus(),
                actualEvaluation.riskScore(),
                actualEvaluation.tags(),
                actualEvaluation.suggestion()
        );
    }

    private List<AlternativeSlotResponse> recommendAlternativeSlots(
            Long userId,
            LocalDate bookingDate,
            Long excludedCourtId,
            LocalTime excludedStart,
            LocalTime excludedEnd
    ) {
        AuthUser authUser = new AuthUser(userId, "", "", UserRole.STUDENT);
        return getStudentRecommendations(authUser, bookingDate).stream()
                .filter(item -> !(Objects.equals(item.courtId(), excludedCourtId)
                        && item.startTime().equals(excludedStart)
                        && item.endTime().equals(excludedEnd)))
                .limit(3)
                .map(item -> new AlternativeSlotResponse(
                        item.courtId(),
                        item.courtNo(),
                        item.courtName(),
                        item.bookingDate(),
                        item.startTime(),
                        item.endTime(),
                        item.score()
                ))
                .toList();
    }

    private Map<Long, SysUser> loadUsers(Set<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userMapper.selectBatchIds(userIds).stream().collect(Collectors.toMap(SysUser::getId, item -> item));
    }

    private Map<Long, Court> loadCourts(Set<Long> courtIds) {
        if (courtIds.isEmpty()) {
            return Map.of();
        }
        return courtMapper.selectBatchIds(courtIds).stream().collect(Collectors.toMap(Court::getId, item -> item));
    }

    private boolean overlaps(LocalTime leftStart, LocalTime leftEnd, LocalTime rightStart, LocalTime rightEnd) {
        return leftStart.isBefore(rightEnd) && leftEnd.isAfter(rightStart);
    }

    private String timeBucket(LocalTime time) {
        return time.truncatedTo(ChronoUnit.MINUTES).toString();
    }

    private double normalized(long value, long maxValue) {
        if (maxValue <= 0L) {
            return 0d;
        }
        return clamp((double) value / (double) maxValue, 0d, 1d);
    }

    private double round(double value) {
        return Math.round(value * 100d) / 100d;
    }

    private double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private record FeatureContext(
            Map<Long, Long> courtUsageCount,
            Map<String, Long> timeBucketUsageCount,
            long maxCourtUsage,
            long maxTimeBucketUsage,
            long maxPossibleCourtUsage
    ) {
    }

    private record UserBehaviorProfile(
            long totalCount,
            long cancelledCount,
            long approvedCount,
            long noShowCount,
            long recentCount,
            long recentApprovedCount,
            Map<DayOfWeek, Long> weekdayCounts,
            Map<String, Long> timeBucketCounts
    ) {
        static UserBehaviorProfile empty() {
            return new UserBehaviorProfile(0, 0, 0, 0, 0, 0, Map.of(), Map.of());
        }

        double cancelRate() {
            return totalCount == 0 ? 0.08d : (double) cancelledCount / (double) totalCount;
        }

        double approvalRate() {
            return totalCount == 0 ? 0.55d : (double) approvedCount / (double) totalCount;
        }

        double noShowRate() {
            return approvedCount == 0 ? 0.05d : (double) noShowCount / (double) approvedCount;
        }

        double recentFrequency() {
            return Math.min(1d, recentCount / 7d);
        }

        double sameWeekdayRatio(DayOfWeek dayOfWeek) {
            return totalCount == 0 ? 0.22d : (double) weekdayCounts.getOrDefault(dayOfWeek, 0L) / (double) totalCount;
        }

        double timePreference(String bucket) {
            return totalCount == 0 ? 0.22d : (double) timeBucketCounts.getOrDefault(bucket, 0L) / (double) totalCount;
        }
    }

    private record RecommendationCandidate(
            Long courtId,
            String courtNo,
            String courtName,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            String weekday,
            String timeBucket,
            double hotness,
            double recentOccupancy,
            double userHabitScore,
            double cancelRate,
            double approvalRate,
            double recentFrequency,
            double conflictDensity,
            boolean hardConflict
    ) {
        String slotKey() {
            return courtId + "|" + bookingDate + "|"
                    + startTime.format(TIME_KEY_FORMATTER) + "|"
                    + endTime.format(TIME_KEY_FORMATTER);
        }
    }

    private record ReviewAssistCandidate(
            Long bookingId,
            String bookingNo,
            Long userId,
            String userName,
            Long courtId,
            String courtName,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            double submitLeadScore,
            double noShowRate,
            double cancelRate,
            double fairnessScore,
            double conflictDensity,
            boolean hasApprovedConflict,
            List<AlternativeSlotResponse> alternativeSlots
    ) {
        String conflictGroupKey() {
            return courtId + "|" + bookingDate + "|" + startTime + "|" + endTime;
        }
    }

    private record RiskCandidate(
            Long bookingId,
            String bookingNo,
            Long userId,
            String userName,
            String courtName,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            String status,
            String checkInStatus,
            long intenseApplyCount,
            boolean lateCancel,
            long sameDayRushCount,
            double cancelRate,
            double noShowRate
    ) {
    }

    private record AiRecommendationRequest(String deviceTarget, LocalDate bookingDate, List<RecommendationCandidate> candidates) {
    }

    private record AiRecommendationResponse(boolean degraded, List<RecommendationScore> recommendations) {
    }

    private record RecommendationScore(
            String slotKey,
            double score,
            double successProbability,
            double conflictRisk,
            List<String> reasons
    ) {
    }

    private record AiReviewAssistRequest(String deviceTarget, List<ReviewAssistCandidate> items) {
    }

    private record AiReviewAssistResponse(boolean degraded, List<ReviewAssistScore> items) {
    }

    private record ReviewAssistScore(Long bookingId, double priorityScore, List<String> reasons) {
    }

    private record AiRiskRequest(String deviceTarget, List<RiskCandidate> items) {
    }

    private record AiRiskResponse(boolean degraded, List<RiskScore> items) {
    }

    private record RiskScore(Long bookingId, double riskScore, List<String> tags, String suggestion) {
    }

    public record RiskEvaluation(Long bookingId, double riskScore, List<String> tags, String suggestion) {
    }
}
