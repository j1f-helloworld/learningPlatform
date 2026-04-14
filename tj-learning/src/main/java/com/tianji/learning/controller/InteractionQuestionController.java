package com.tianji.learning.controller;


import com.tianji.common.domain.dto.PageDTO;
import com.tianji.learning.domain.dto.QuestionFormDTO;
import com.tianji.learning.domain.vo.QuestionVO;
import com.tianji.learning.service.IInteractionQuestionService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import javax.validation.Valid;
import com.tianji.learning.domain.query.QuestionPageQuery;
/**
 * <p>
 * 互动提问的问题表 前端控制器
 * </p>
 *
 * @author j1f
 * @since 2026-04-12
 */
@RestController
@RequestMapping("/questions")
@Api(tags = "互动提问的问题接口")
@RequiredArgsConstructor
public class InteractionQuestionController {
    private final IInteractionQuestionService interactionQuestionService;
    @PostMapping
    @ApiOperation(value = "保存问题")
    public void saveQuestion(@Valid @RequestBody QuestionFormDTO questionFormDTO) {
            interactionQuestionService.saveQuestion(questionFormDTO);
    }
    @GetMapping("/page")
    @ApiOperation(value = "分页查询问题")
    public PageDTO<QuestionVO> pageQuestion(QuestionPageQuery pageQuery) {
          return interactionQuestionService.pageQuestion(pageQuery);
    }
    @GetMapping("/{id}")
    @ApiOperation(value = "根据id查询问题")
    public QuestionVO queryQuestion(@PathVariable Long id) {
        return interactionQuestionService.queryQuestionById(id);
    }
}
