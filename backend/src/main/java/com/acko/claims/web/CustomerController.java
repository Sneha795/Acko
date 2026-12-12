package com.acko.claims.web;

import com.acko.claims.dto.ClaimDetail;
import com.acko.claims.dto.ClaimRequest;
import com.acko.claims.dto.GarageDto;
import com.acko.claims.dto.PolicyDto;
import com.acko.claims.dto.SimulateRequest;
import com.acko.claims.dto.SimulationResponse;
import com.acko.claims.dto.VerifyRequest;
import com.acko.claims.service.BadRequestException;
import com.acko.claims.service.ClaimService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api")
public class CustomerController {

    private final ClaimService claimService;

    public CustomerController(ClaimService claimService) {
        this.claimService = claimService;
    }

    /**
     * Privacy gate: a customer must enter BOTH policy number and vehicle
     * registration number. Only when both match is any policy/claim data
     * returned. There is deliberately no public policy listing endpoint.
     */
    @PostMapping("/customer/verify")
    public PolicyDto verify(@RequestBody VerifyRequest request) {
        return claimService.verifyPolicy(request.policyNo(), request.regNo());
    }

    @GetMapping("/garages")
    public List<GarageDto> garages() {
        return claimService.garages();
    }

    /** File a new claim. Server generates the claim_id (CL-nnnn) when absent. */
    @PostMapping("/customer/claims")
    public ClaimDetail file(@RequestBody ClaimRequest request) {
        return claimService.file(request);
    }

    /**
     * Pre-submission financial simulator: compares claiming (estimated payout
     * after depreciation/deductible, minus the NCB that a paid claim resets)
     * against paying for the repairs yourself. Same privacy gate as filing.
     */
    @PostMapping("/customer/simulate")
    public SimulationResponse simulate(@RequestBody SimulateRequest request) {
        return claimService.simulate(request);
    }

    /** All claims on a policy — requires the matching reg_no (privacy gate). */
    @GetMapping("/customer/claims")
    public List<ClaimDetail> myClaims(@RequestParam(name = "policy_no") String policyNo,
                                      @RequestParam(name = "reg_no") String regNo) {
        if (regNo == null || regNo.isBlank()) {
            throw new BadRequestException("reg_no query parameter is required");
        }
        return claimService.customerClaims(policyNo, regNo);
    }
}
