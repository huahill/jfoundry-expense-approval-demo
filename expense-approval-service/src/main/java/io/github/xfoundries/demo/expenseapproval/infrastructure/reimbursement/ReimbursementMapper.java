package io.github.xfoundries.demo.expenseapproval.infrastructure.reimbursement;

import java.time.Instant;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;

public interface ReimbursementMapper extends BaseMapper<ReimbursementData> {

    default int settle(String claimId, String outcome, Instant settledAt) {
        return update(null, new LambdaUpdateWrapper<ReimbursementData>()
                .set(ReimbursementData::getOutcome, outcome)
                .set(ReimbursementData::getSettledAt, settledAt)
                .set(ReimbursementData::getUpdatedAt, settledAt)
                .eq(ReimbursementData::getClaimId, claimId)
                .isNull(ReimbursementData::getSettledAt));
    }
}
